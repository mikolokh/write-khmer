import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}

// ---------------------------------------------------------------------------------------------
// Built-in layouts and themes are plain JSON files under src/commonMain/builtin/ (editable without
// touching code). This task embeds them into a generated Kotlin source so the engine has its
// defaults on every platform without file I/O at keyboard start-up.
// ---------------------------------------------------------------------------------------------
val builtinDir = layout.projectDirectory.dir("src/commonMain/builtin")
val generateBuiltIns by tasks.registering {
    val inDir = builtinDir
    val outDir = layout.buildDirectory.dir("generated/builtin/kotlin")
    inputs.dir(inDir)
    outputs.dir(outDir)
    doLast {
        val root = inDir.asFile
        val sb = StringBuilder()
        sb.append("// GENERATED from core/src/commonMain/builtin by :core:generateBuiltIns. Do not edit.\n")
        sb.append("package org.khmerkb.core.builtin\n\n")
        sb.append("internal object BuiltInResources {\n    val files: Map<String, String> = mapOf(\n")
        root.walkTopDown().filter { it.isFile && it.extension in setOf("json", "txt") }.sortedBy { it.path }.forEach { f ->
            val rel = f.relativeTo(root).invariantSeparatorsPath
            val content = f.readText(Charsets.UTF_8)
            require(!content.contains("\"\"\"")) { "$rel must not contain triple quotes" }
            // A JVM string constant holds at most 65535 bytes (Khmer = 3 bytes/char), so split big files.
            // Split only at line ends: a split inside an emoji (surrogate pair) would corrupt it.
            val pieces = mutableListOf(StringBuilder())
            for (line in content.split('\n').let { ls -> ls.mapIndexed { i, l -> if (i < ls.lastIndex) l + "\n" else l } }) {
                if (pieces.last().length + line.length > 8000 && pieces.last().isNotEmpty()) pieces += StringBuilder()
                pieces.last().append(line)
            }
            val chunks = pieces.map { "\"\"\"" + it.toString().replace("$", "\${'$'}") + "\"\"\"" }
            sb.append("        \"").append(rel).append("\" to ")
            if (chunks.size == 1) sb.append(chunks[0])
            else sb.append("listOf(\n            ").append(chunks.joinToString(",\n            ")).append(",\n        ).joinToString(\"\")")
            sb.append(",\n")
        }
        sb.append("    )\n}\n")
        val out = outDir.get().file("org/khmerkb/core/builtin/BuiltInResources.kt").asFile
        out.parentFile.mkdirs()
        out.writeText(sb.toString(), Charsets.UTF_8)
    }
}

kotlin {
    // Consumed by the Android app (Android modules can depend on a KMP JVM target).
    jvm()

    // iOS: built on macOS only → KhmerCore.xcframework for the app + keyboard extension.
    val xcf = XCFramework("KhmerCore")
    listOf(iosX64(), iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "KhmerCore"
            isStatic = true // static keeps the extension's memory footprint and launch time down
            xcf.add(this)
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateBuiltIns)
            dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
