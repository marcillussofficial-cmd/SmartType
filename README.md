# SmartType

Version 1.2 · Developed by Exofy LLC

SmartType is a simple on-screen keyboard that runs in the browser. It opens with a loading screen, then walks you through a short setup: pick a theme and options, turn on the keyboard, then make it your keyboard.

## Setup options

- Theme (Dark or White)
- Auto-capitalize
- Double-space period
- Key preview
- Vibrate on key press
- Text size (Small, Medium, Large)

Your theme and setup choices are saved in the browser. Use **Setup** in the top bar to change them later.

## Run it

Open `index.html` in a browser. No install or build step is needed.

## Build the zip on GitHub

1. Push this folder to a GitHub repository.
2. The workflow in `.github/workflows/build.yml` runs on every push to `main` and builds `SmartType-v1.2.zip`.
3. Download the zip from the run's **Artifacts** section.
4. To publish a release, push a tag: `git tag v1.2 && git push origin v1.2`. The zip is attached to the release automatically.

When you change the version, update `APP_VERSION` in `build.yml`.
