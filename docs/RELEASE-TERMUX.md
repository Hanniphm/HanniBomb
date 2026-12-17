# Release build from Termux

This source uses a GitHub Actions secret for the release JKS. The keystore file
must **never** be committed to this public repository.

## 1. Upload signing secrets

Put `hannibomb-release.jks` in Android's Download folder, then in Termux:

```bash
pkg update -y
pkg install git gh openjdk-21 coreutils unzip -y
termux-setup-storage
gh auth login -h github.com -p https -w
cd ~/Hannibomb
bash scripts/setup-release-secrets.sh
```

The script prompts privately for the keystore password, alias, and key password.
It creates/updates these repository Actions secrets:

- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEYSTORE_ALIAS`
- `KEYSTORE_KEY_PASSWORD`

The workflow decodes the JKS into the runner's temporary directory, checks the
store password and alias with `keytool`, then creates the ignored
`android/signing.properties` file for Gradle. The workflow no longer needs a
separate `Hanniphm/keystores` repository or `KEYSTORES_SSH_KEY`.

Keep `GH_PAT` configured if your repository's private dependency checkout
requires it. Optional Telegram notification secrets are unrelated to signing.

## 2. Push source to GitHub

From the extracted project root:

```bash
git init -b main
git config user.name "hanni_phmm"
git config user.email "YOUR_GITHUB_EMAIL"
git add -A
git status
git commit -m "Initial import: hannibomb"
git remote add origin https://github.com/Hanniphm/Hannibomb.git
git push -u origin main
```

If the remote already has commits, do not force-push; fetch and reconcile first.

## 3. Run a Release build

```bash
gh workflow run build.yml --repo Hanniphm/Hannibomb --ref main -f variant=Release
gh run list --repo Hanniphm/Hannibomb --workflow build.yml --limit 5
```

Copy the run ID, then monitor it:

```bash
gh run watch RUN_ID --repo Hanniphm/Hannibomb --exit-status
```

Download its artifacts:

```bash
mkdir -p ~/storage/downloads/hannibomb-release
gh run download RUN_ID --repo Hanniphm/Hannibomb \
  --dir ~/storage/downloads/hannibomb-release
```

Expected output includes the signed manager APK, module ZIP, and SHA-256 file.

## Security notes

- Never run `git add *.jks`, never commit `signing.properties`, and never paste
  passwords into shell command arguments.
- Do not upload the JKS as a normal repository file or attach it to a public
  release.
- If the release signing key is lost, an installed app signed with another key
  cannot be updated in place under the same Android package ID.

## 4. Publish a GitHub Release (optional)

`build.yml` with `variant=Release` produces signed Release artifacts, but does
not publish a GitHub Release entry. To create a versioned GitHub Release, first
ensure the source is pushed and choose a version newer than the current
`Cargo.toml` version:

```bash
gh workflow run release.yml --repo Hanniphm/Hannibomb --ref main \
  -f version=2.3.1
```

The `release.yml` workflow uses the same four `KEYSTORE_*` secrets, bumps the
version, creates a tag, builds the signed APK/module ZIP, and publishes the
assets to the GitHub Releases page. Do not dispatch the same version twice.
