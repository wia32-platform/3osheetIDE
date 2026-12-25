# Contributing

Thanks for considering a contribution to 3osheet.

## Before you start

- Search existing issues and discussions to avoid duplicate work.
- For substantial changes, open an issue first to discuss the proposed approach.
- Do not include credentials, private project files, generated build output, or unrelated binary artifacts.

## Development setup

1. Install JDK 17 or newer.
2. Clone the repository.
3. Run `./gradlew` (Windows: `gradlew.bat`).
4. Run the desktop application with `./gradlew :app:run` in a graphical desktop session.

The first build requires network access to download Gradle and Maven dependencies.

## Pull requests

- Keep changes focused and explain the motivation.
- Preserve existing project-file behavior unless a breaking change is intentional and documented.
- Add tests when practical.
- Run `./gradlew build` and report the result in the pull request.
- Update documentation when commands, dependencies, or user-facing behavior changes.

## Code style

Use UTF-8, four spaces for Java indentation, descriptive names, and small methods with clear responsibilities. Avoid committing IDE metadata, caches, compiled classes, or build outputs.
