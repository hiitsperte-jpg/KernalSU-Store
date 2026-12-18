package com.example.data

data class DefaultRepositorySeed(
    val name: String,
    val owner: String,
    val description: String,
    val url: String
)

/**
 * Curated list of real, publicly hosted community module repositories
 * (MMRL json-v2 format and KernelSU-Next index format).
 * Modules are always fetched live from these URLs — never hardcoded.
 */
object DefaultRepositories {
    val entries: List<DefaultRepositorySeed> = listOf(
        DefaultRepositorySeed(
            name = "Magisk Modules Alt Repo",
            owner = "Magisk-Modules-Alt-Repo",
            description = "Community MMRL json-v2 module index compatible with KernelSU, KernelSU Next, Magisk, and APatch.",
            url = "https://magisk-modules-alt-repo.github.io/json-v2/json/modules.json"
        ),
        DefaultRepositorySeed(
            name = "Googlers Magisk Repo (GMR)",
            owner = "Googlers-Repo",
            description = "MMRL json-v2 repository featuring curated root modules with categories and release tracking.",
            url = "https://gr.dergoogler.com/gmr/json/modules.json"
        ),
        DefaultRepositorySeed(
            name = "KernelSU Next Modules",
            owner = "KernelSU-Next",
            description = "Official KernelSU-Next community module directory linking directly to module GitHub releases.",
            url = "https://raw.githubusercontent.com/KernelSU-Next/KernelSU-Next-Modules-Repo/main/modules.json"
        )
    )

    val deprecatedUrls: List<String> = listOf(
        "https://apt.izzysoft.de/magisk/json/modules.json"
    )
}
