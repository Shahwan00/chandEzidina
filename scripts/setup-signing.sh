#!/usr/bin/env bash
# One-time Android signing setup. Run locally in your own GitHub Codespace.
# Never commit or share the generated key, password, or backup ZIP.
set -Eeuo pipefail
umask 077

REPO="Shahwan00/chandEzidina"
PROJECT="$(git rev-parse --show-toplevel)"
SIGN_DIR="$HOME/ezidi-signing"
KEYSTORE="$SIGN_DIR/akademiya.jks"
PASSWORD_FILE="$SIGN_DIR/password.txt"
BACKUP_DIR="$PROJECT/.signing-backup"
BACKUP_ZIP="$BACKUP_DIR/Akademiya-Ezidi1-KEEP-PRIVATE.zip"

for tool in gh keytool openssl base64 zip; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "Missing required tool: $tool"
    echo "Ask for help installing this tool. No secrets have been shared."
    exit 1
  fi
done

mkdir -p "$SIGN_DIR" "$BACKUP_DIR"
chmod 700 "$SIGN_DIR" "$BACKUP_DIR"

if [[ -f "$KEYSTORE" && ! -f "$PASSWORD_FILE" ]] || [[ ! -f "$KEYSTORE" && -f "$PASSWORD_FILE" ]]; then
  echo "Found incomplete signing files. Stopping to protect the existing key."
  exit 1
fi

if [[ ! -f "$KEYSTORE" ]]; then
  PASSWORD="$(openssl rand -hex 24)"
  printf '%s\n' "$PASSWORD" > "$PASSWORD_FILE"
  chmod 600 "$PASSWORD_FILE"
  keytool -genkeypair -noprompt -keystore "$KEYSTORE" -storetype PKCS12 \
    -alias akademiya -keyalg RSA -keysize 3072 -validity 10000 \
    -storepass "$PASSWORD" -keypass "$PASSWORD" \
    -dname "CN=Akademiya Ezidi1, O=Akademiya Ezidi"
  chmod 600 "$KEYSTORE"
else
  PASSWORD="$(cat "$PASSWORD_FILE")"
fi

# Always create a local backup BEFORE trying to upload GitHub secrets.
RECOVERY="$SIGN_DIR/RECOVERY-KEEP-PRIVATE.txt"
printf 'Application: Akademiya Ezidi1\nKey alias: akademiya\nKeystore and key password: %s\n' "$PASSWORD" > "$RECOVERY"
chmod 600 "$RECOVERY"
zip -j -q -FS "$BACKUP_ZIP" "$KEYSTORE" "$RECOVERY"
chmod 600 "$BACKUP_ZIP"
echo "Local backup created at: .signing-backup/Akademiya-Ezidi1-KEEP-PRIVATE.zip"
echo "IMPORTANT: Download this ZIP to secure offline storage. Never commit or share it."

# Codespaces exports a restricted GITHUB_TOKEN. Explicitly ignore it for secrets
# management, allowing the user's own GitHub CLI browser authentication instead.
if ! env -u GH_TOKEN -u GITHUB_TOKEN gh auth status --hostname github.com >/dev/null 2>&1; then
  echo "GitHub needs your approval to store the four signing secrets."
  echo "Complete the GitHub CLI browser login using your own account."
  if ! env -u GH_TOKEN -u GITHUB_TOKEN gh auth login --hostname github.com --web --scopes repo; then
    echo "GitHub login was not completed; key and backup remain in the Codespace."
    exit 1
  fi
fi

TEMP_SECRETS="$(mktemp)"
trap 'rm -f "$TEMP_SECRETS"' EXIT
chmod 600 "$TEMP_SECRETS"
{
  printf 'ANDROID_KEYSTORE_BASE64=%s\n' "$(base64 -w 0 "$KEYSTORE")"
  printf 'ANDROID_KEYSTORE_PASSWORD=%s\n' "$PASSWORD"
  printf 'ANDROID_KEY_ALIAS=akademiya\n'
  printf 'ANDROID_KEY_PASSWORD=%s\n' "$PASSWORD"
} > "$TEMP_SECRETS"

if env -u GH_TOKEN -u GITHUB_TOKEN gh secret set --repo "$REPO" --app actions --env-file "$TEMP_SECRETS"; then
  echo "SUCCESS: All four Android signing secrets are configured."
  echo "You can now run Build Android APK with release=true in GitHub Actions."
else
  echo "GitHub denied permission to write repository secrets."
  echo "The local key and backup remain in your Codespace; no secret was committed."
  exit 1
fi
