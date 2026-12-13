# AltarSMP Maven build project

This project was assembled from the decompiled ZIP you uploaded. It is a Maven project targeting Java 21.

## Build on GitHub

1. Create a new **private** repository on GitHub.
2. Extract this ZIP on your computer.
3. Upload the contents of this folder to the repository (the `pom.xml` must be at the repository root).
4. Open the repository's **Actions** tab.
5. If prompted, allow GitHub Actions.
6. Run **Build AltarSMP** using **Run workflow**, or push a commit to `main`.
7. Open the completed workflow run and download the `AltarSMP-JAR` artifact.

## Important limitation

The Java files came from a decompiler, not the original developer source project. Decompiled Java can contain errors or missing information and may not compile without manual fixes. If the build fails, open the workflow run, copy the first actual `[ERROR]` lines from the Maven log, and use those to fix the source. This project does not include the proposed Sundial implementation.

Keep the repository private because it contains your plugin's source and configuration.
