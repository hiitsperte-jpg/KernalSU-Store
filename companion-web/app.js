(() => {
  const STORAGE_KEY = "ksu_store_repos_v1";
  const THEME_KEY = "ksu_store_theme_v1";

  const addRepoForm = document.getElementById("addRepoForm");
  const repoUrlInput = document.getElementById("repoUrlInput");
  const statusBanner = document.getElementById("statusBanner");
  const repoListEl = document.getElementById("repoList");
  const modulesGridEl = document.getElementById("modulesGrid");
  const searchInput = document.getElementById("searchInput");
  const categorySelect = document.getElementById("categorySelect");
  const themeToggle = document.getElementById("themeToggle");

  const DEFAULT_REPOS = [
    { name: "Magisk Modules Alt Repo", url: "https://magisk-modules-alt-repo.github.io/json-v2/json/modules.json" },
    { name: "Googlers Magisk Repo (GMR)", url: "https://gr.dergoogler.com/gmr/json/modules.json" },
    { name: "KernelSU Next Modules", url: "https://raw.githubusercontent.com/KernelSU-Next/KernelSU-Next-Modules-Repo/main/modules.json" }
  ];

  let repos = loadSavedRepos();

  function loadSavedRepos() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw === null) return DEFAULT_REPOS.map(r => ({ ...r, modules: [] }));
      const parsed = JSON.parse(raw);
      return Array.isArray(parsed) ? parsed : [];
    } catch {
      return DEFAULT_REPOS.map(r => ({ ...r, modules: [] }));
    }
  }

  function saveRepos() {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(repos.map(r => ({ url: r.url, name: r.name }))));
  }

  function showStatus(msg, isError = false) {
    statusBanner.textContent = msg;
    statusBanner.classList.toggle("error", isError);
    statusBanner.classList.remove("hidden");
  }

  function normalizeGitHubRaw(url) {
    const m = url.match(/^https:\/\/github\.com\/([^/]+)\/([^/]+)\/blob\/(.+)$/);
    return m ? `https://raw.githubusercontent.com/${m[1]}/${m[2]}/${m[3]}` : url;
  }

  function isSafeHttpsUrl(raw) {
    try {
      const parsed = new URL(raw);
      return parsed.protocol === "https:";
    } catch {
      return false;
    }
  }

  function sanitizeText(val) {
    return typeof val === "string" ? val.trim() : "";
  }

  async function fetchRepository(rawUrl) {
    const normalized = normalizeGitHubRaw(rawUrl.trim());
    if (!isSafeHttpsUrl(normalized)) {
      throw new Error("Only valid HTTPS repository URLs are allowed.");
    }

    let response;
    try {
      response = await fetch(normalized, { headers: { Accept: "application/json" } });
    } catch {
      throw new Error("Network or CORS error. Ensure the host allows browser fetches (GitHub raw supports CORS).");
    }

    if (!response.ok) {
      throw new Error(`HTTP ${response.status} while fetching manifest.`);
    }

    let json;
    try {
      json = await response.json();
    } catch {
      throw new Error("Invalid JSON syntax returned by repository.");
    }

    if (Array.isArray(json)) {
      const modules = json
        .filter(m => m && typeof m.name === "string" && isSafeHttpsUrl(m.repoUrl || m.download || ""))
        .map(m => ({
          id: sanitizeText(m.id || m.name),
          name: sanitizeText(m.name),
          developer: sanitizeText(m.developer || m.author),
          description: sanitizeText(m.description),
          version: sanitizeText(m.version),
          category: sanitizeText(m.category || (Array.isArray(m.categories) ? m.categories[0] : "")),
          download: sanitizeText(m.download || m.zipUrl || m.repoUrl),
          sha256: "",
          github: isSafeHttpsUrl(m.repoUrl || m.github || "") ? sanitizeText(m.repoUrl || m.github) : "",
          android: sanitizeText(m.android),
          kernelsu: null,
          kernelsu_next: normalized.toLowerCase().includes("kernelsu-next") ? true : null,
          repoName: normalized.toLowerCase().includes("kernelsu-next") ? "KernelSU Next Modules" : "Community Repository"
        }));
      return { url: normalized, name: modules[0]?.repoName || "Community Repository", modules };
    }

    if (!json || typeof json.name !== "string" || !Array.isArray(json.modules)) {
      throw new Error('Manifest must contain string "name" and array "modules".');
    }

    const modules = json.modules
      .map(m => {
        if (!m || typeof m.id !== "string") return null;
        const versions = Array.isArray(m.versions) ? m.versions : [];
        const latest = versions.length > 0 ? versions[versions.length - 1] : null;
        const dl = m.download || m.download_url || m.zipUrl || (latest && latest.zipUrl) || "";
        if (!isSafeHttpsUrl(dl)) return null;
        return {
          id: sanitizeText(m.id),
          name: sanitizeText(m.name || m.id),
          developer: sanitizeText(m.developer || m.author),
          description: sanitizeText(m.description),
          version: sanitizeText(m.version || (latest && latest.version) || ""),
          category: sanitizeText(m.category || (Array.isArray(m.categories) ? m.categories[0] : "")),
          download: sanitizeText(dl),
          sha256: /^[a-fA-F0-9]{64}$/.test(sanitizeText(m.sha256)) ? sanitizeText(m.sha256).toLowerCase() : "",
          github: isSafeHttpsUrl(m.github || m.source || (m.track && m.track.source) || "")
            ? sanitizeText(m.github || m.source || (m.track && m.track.source))
            : "",
          android: sanitizeText(m.android || (m.minApi ? `API ${m.minApi}+` : "")),
          kernelsu: typeof m.kernelsu === "boolean" ? m.kernelsu : null,
          kernelsu_next: typeof m.kernelsu_next === "boolean" ? m.kernelsu_next : null,
          repoName: sanitizeText(json.name)
        };
      })
      .filter(Boolean);

    return { url: normalized, name: sanitizeText(json.name), modules };
  }

  async function verifyAndDownload(mod, btn) {
    const original = btn.textContent;
    btn.disabled = true;
    btn.textContent = "Fetching…";
    try {
      const res = await fetch(mod.download);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const buffer = await res.arrayBuffer();

      let verificationNote = "No SHA-256 supplied by repository.";
      if (mod.sha256 && window.crypto && window.crypto.subtle) {
        const digest = await window.crypto.subtle.digest("SHA-256", buffer);
        const hex = Array.from(new Uint8Array(digest)).map(b => b.toString(16).padStart(2, "0")).join("");
        if (hex !== mod.sha256) {
          showStatus(`Checksum mismatch for ${mod.name}! Download aborted.`, true);
          return;
        }
        verificationNote = "SHA-256 verified via Web Crypto API.";
      }

      const blob = new Blob([buffer], { type: "application/zip" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `${mod.id.replace(/[^a-zA-Z0-9._-]/g, "_")}.zip`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
      showStatus(`Downloaded ${mod.name}. ${verificationNote}`);
    } catch {
      showStatus("Browser download blocked by CORS or network error. Opening direct link instead.", true);
      window.open(mod.download, "_blank", "noopener,noreferrer");
    } finally {
      btn.disabled = false;
      btn.textContent = original;
    }
  }

  function renderRepos() {
    repoListEl.textContent = "";
    repos.forEach((repo, idx) => {
      const pill = document.createElement("span");
      pill.className = "repo-pill";
      const label = document.createElement("span");
      label.textContent = `${repo.name} (${(repo.modules || []).length})`;
      const removeBtn = document.createElement("button");
      removeBtn.type = "button";
      removeBtn.textContent = "×";
      removeBtn.setAttribute("aria-label", `Remove ${repo.name}`);
      removeBtn.addEventListener("click", () => {
        repos.splice(idx, 1);
        saveRepos();
        renderRepos();
        renderModules();
      });
      pill.append(label, removeBtn);
      repoListEl.appendChild(pill);
    });
  }

  function renderModules() {
    modulesGridEl.textContent = "";
    const q = searchInput.value.trim().toLowerCase();
    const cat = categorySelect.value.trim().toLowerCase();

    const allModules = repos.flatMap(r => r.modules || []);
    const filtered = allModules.filter(m => {
      const matchesQ = !q ||
        m.name.toLowerCase().includes(q) ||
        m.developer.toLowerCase().includes(q) ||
        m.description.toLowerCase().includes(q) ||
        m.repoName.toLowerCase().includes(q);
      const matchesCat = !cat || m.category.toLowerCase().includes(cat);
      return matchesQ && matchesCat;
    });

    if (allModules.length === 0) {
      const empty = document.createElement("div");
      empty.className = "card";
      const title = document.createElement("h3");
      title.textContent = "No Repositories Added";
      const p = document.createElement("p");
      p.className = "muted";
      p.textContent = "Paste an HTTPS GitHub raw repository JSON URL above to browse real KernelSU and KernelSU Next modules.";
      empty.append(title, p);
      modulesGridEl.appendChild(empty);
      return;
    }

    if (filtered.length === 0) {
      const empty = document.createElement("div");
      empty.className = "card";
      empty.textContent = "No modules match your current search or category filter.";
      modulesGridEl.appendChild(empty);
      return;
    }

    filtered.forEach(mod => {
      const card = document.createElement("article");
      card.className = "module-card";

      const head = document.createElement("div");
      head.className = "module-head";
      const title = document.createElement("h3");
      title.textContent = mod.name;
      const ver = document.createElement("span");
      ver.className = "version";
      ver.textContent = mod.version ? `v${mod.version.replace(/^v/, "")}` : "";
      head.append(title, ver);

      const meta = document.createElement("div");
      meta.className = "muted";
      meta.textContent = `${mod.developer || "Unspecified"} · ${mod.repoName}`;

      const desc = document.createElement("p");
      desc.textContent = mod.description || "No description supplied.";

      const badges = document.createElement("div");
      badges.className = "badges";
      if (mod.kernelsu === true) {
        const b = document.createElement("span"); b.className = "badge ok"; b.textContent = "KernelSU"; badges.appendChild(b);
      }
      if (mod.kernelsu_next === true) {
        const b = document.createElement("span"); b.className = "badge ok"; b.textContent = "KernelSU Next"; badges.appendChild(b);
      }
      if (mod.android) {
        const b = document.createElement("span"); b.className = "badge"; b.textContent = mod.android; badges.appendChild(b);
      }
      const shaBadge = document.createElement("span");
      shaBadge.className = mod.sha256 ? "badge ok" : "badge warn";
      shaBadge.textContent = mod.sha256 ? "SHA-256" : "No SHA-256";
      badges.appendChild(shaBadge);

      const actions = document.createElement("div");
      actions.className = "card-actions";
      const dlBtn = document.createElement("button");
      dlBtn.type = "button";
      dlBtn.className = "btn btn-primary";
      dlBtn.textContent = "Download & Verify";
      dlBtn.addEventListener("click", () => verifyAndDownload(mod, dlBtn));
      actions.appendChild(dlBtn);

      if (mod.github) {
        const ghLink = document.createElement("a");
        ghLink.className = "btn btn-tonal";
        ghLink.href = mod.github;
        ghLink.target = "_blank";
        ghLink.rel = "noopener noreferrer";
        ghLink.textContent = "Source";
        actions.appendChild(ghLink);
      }

      card.append(head, meta, desc, badges, actions);
      modulesGridEl.appendChild(card);
    });
  }

  addRepoForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const url = repoUrlInput.value.trim();
    if (!url) return;
    showStatus("Fetching repository manifest…");
    try {
      const repo = await fetchRepository(url);
      const existingIdx = repos.findIndex(r => r.url === repo.url);
      if (existingIdx >= 0) repos[existingIdx] = repo;
      else repos.push(repo);
      saveRepos();
      repoUrlInput.value = "";
      renderRepos();
      renderModules();
      showStatus(`Loaded "${repo.name}" (${repo.modules.length} module(s)).`);
    } catch (err) {
      showStatus(err.message || "Failed to load repository.", true);
    }
  });

  searchInput.addEventListener("input", renderModules);
  categorySelect.addEventListener("change", renderModules);

  const savedTheme = localStorage.getItem(THEME_KEY) || "dark";
  document.documentElement.dataset.theme = savedTheme;
  themeToggle.addEventListener("click", () => {
    const next = document.documentElement.dataset.theme === "light" ? "dark" : "light";
    document.documentElement.dataset.theme = next;
    localStorage.setItem(THEME_KEY, next);
  });

  // Refresh saved repos on load
  (async () => {
    renderRepos();
    renderModules();
    for (let i = 0; i < repos.length; i++) {
      try {
        const updated = await fetchRepository(repos[i].url);
        repos[i] = updated;
      } catch (err) {
        showStatus(`Could not refresh ${repos[i].name}: ${err.message}`, true);
      }
    }
    renderRepos();
    renderModules();
  })();
})();
