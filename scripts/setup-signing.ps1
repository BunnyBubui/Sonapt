# Run in PowerShell with GitHub CLI and JDK installed. Keep the key and password private.
$ErrorActionPreference = 'Stop'
$repo = 'BunnyBubui/Sonapt'
$dir = Join-Path $HOME '.sonapt-signing'
New-Item -ItemType Directory -Force $dir | Out-Null
$key = Join-Path $dir 'sonapt.p12'
gh auth status
if ($LASTEXITCODE -ne 0) { throw 'Run gh auth login first' }
if (!(Test-Path $key)) {
  keytool -genkeypair -storetype PKCS12 -keystore $key -alias sonapt -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Sonapt"
  if ($LASTEXITCODE -ne 0) { throw 'Key generation failed' }
}
[Convert]::ToBase64String([IO.File]::ReadAllBytes($key)) | gh secret set SONAPT_KEYSTORE_BASE64 --repo $repo
if ($LASTEXITCODE -ne 0) { throw 'Secret upload failed' }
Write-Host 'Enter the SAME keystore password (hidden prompt):'
gh secret set SONAPT_SIGNING_PASSWORD --repo $repo
if ($LASTEXITCODE -ne 0) { throw 'Password secret upload failed' }
Write-Host "Backup the private signing key securely: $key"
gh workflow run android.yml --repo $repo --ref main
if ($LASTEXITCODE -ne 0) { throw 'Start workflow from GitHub Actions manually' }
