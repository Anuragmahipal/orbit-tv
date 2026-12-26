# Orbit TV

A home screen, screen saver and phone notepad for Android TV, meant to be set up by Claude Code together with the TV's owner.
To set up, change or undo it on a TV, use the `orbit-tv` skill.

## Rules

- Back up before the first change, and make only changes that can be undone. Disable apps; uninstall only what the owner names.
- Ask before: replacing the home screen, giving notification access, putting anything online, or removing anything.
- Photos stay on the owner's computer and TV. Never upload or commit them.
- Never print, commit or paste keys. `.gitignore` lists the private files; don't force-add them.
- If someone is watching, wait. Don't press keys on a TV in use.
- Say what was really tested on the TV and what was not.
- At the end, the owner switches debugging off, and you check that it is closed.

## Layout

- `launcher/` the app: plain Java views, no Gradle. `build.sh` builds, `deploy.sh` installs.
- `launcher/app/assets/orbit.json` settings for one home (private, made from `launcher/orbit.example.json`).
- `notepad/` the phone page and its Firebase rules.
- `examples/` clean-up lists from one real TV.
