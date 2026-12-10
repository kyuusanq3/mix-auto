# Publishes a signed APK to GitHub Releases after a local build (see ../SKILL.md).
# Mix Auto:
#   .\publish-release.ps1 -Version "0.0.19" -CommitMessage "feat: ..." -NotesFile "C:\Temp\notes.md"
# Max Auto incremental release (code word "max"):
#   .\publish-release.ps1 -Version "0.1.25" -CommitMessage "feat: ..." -NotesFile "C:\Temp\notes.md" -Max
#
# Auth (pick one):
#   gh auth login                          # preferred after: winget install GitHub.cli
#   $env:GITHUB_TOKEN = "ghp_..."          # PAT with repo scope (REST API fallback)

param(
    [Parameter(Mandatory)]
    [string]$Version,

    [Parameter(Mandatory)]
    [string]$CommitMessage,

    [Parameter(Mandatory)]
    [string]$NotesFile,

    [string]$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..\..")).Path,
    [string]$Branch = "dev",
    [string]$Repo = "kyuusanq3/mix-auto",

    [switch]$Draft,
    [switch]$Max
)

$ErrorActionPreference = "Stop"
$MaxBranch = "gmaps-dev"
$MaxAssetName = "max-auto.apk"
$MixAssetName = "mix-auto.apk"

function Add-GhToPath {
    if (Get-Command gh -ErrorAction SilentlyContinue) { return $true }
    $candidates = @(
        "$env:ProgramFiles\GitHub CLI\gh.exe",
        "${env:ProgramFiles(x86)}\GitHub CLI\gh.exe",
        "$env:LOCALAPPDATA\Programs\GitHub CLI\gh.exe"
    )
    foreach ($exe in $candidates) {
        if (Test-Path $exe) {
            $env:Path = "$(Split-Path $exe -Parent);$env:Path"
            return $true
        }
    }
    return $false
}

function Test-GhAuthenticated {
    if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { return $false }
    gh auth status 2>&1 | Out-Null
    return $LASTEXITCODE -eq 0
}

function Publish-ReleaseViaGh {
    param(
        [string]$Tag,
        [string]$ApkPath,
        [string]$Repo,
        [string]$NotesFile,
        [string]$Title,
        [string]$Target,
        [switch]$Draft,
        [switch]$NotLatest
    )

    $releaseArgs = @(
        "release", "create", $Tag,
        $ApkPath,
        "--repo", $Repo,
        "--title", $Title,
        "--notes-file", $NotesFile
    )
    if ($Target) { $releaseArgs += @("--target", $Target) }
    if ($NotLatest) { $releaseArgs += "--latest=false" }
    if ($Draft) { $releaseArgs += "--draft" }

    gh @releaseArgs
    if ($LASTEXITCODE -ne 0) { throw "gh release create failed" }
}

function Publish-ReleaseViaApi {
    param(
        [string]$Tag,
        [string]$ApkPath,
        [string]$Repo,
        [string]$NotesFile,
        [string]$Title,
        [string]$AssetName,
        [string]$Target,
        [switch]$Draft,
        [switch]$NotLatest
    )

    $token = $env:GITHUB_TOKEN
    if ([string]::IsNullOrWhiteSpace($token)) {
        throw @"
GitHub auth not configured. Use one of:
  1. Install gh:  winget install --id GitHub.cli -e
     Then login:  gh auth login
  2. Set a PAT:   `$env:GITHUB_TOKEN = 'ghp_...'   (repo scope)
     Create at:   https://github.com/settings/tokens
"@
    }

    $apiHeaders = @{
        Authorization          = "Bearer $token"
        Accept                 = "application/vnd.github+json"
        "X-GitHub-Api-Version" = "2022-11-28"
    }

    $notesBody = Get-Content -Path $NotesFile -Raw -Encoding UTF8
    $releasePayload = @{
        tag_name = $Tag
        name     = $Title
        body     = $notesBody
        draft    = [bool]$Draft
    }
    if ($Target) { $releasePayload.target_commitish = $Target }
    if ($NotLatest) { $releasePayload.make_latest = $false }

    Write-Host "Creating GitHub release via API..."
    $release = Invoke-RestMethod `
        -Uri "https://api.github.com/repos/$Repo/releases" `
        -Method Post `
        -Headers $apiHeaders `
        -Body ($releasePayload | ConvertTo-Json -Depth 4) `
        -ContentType "application/json; charset=utf-8"

    $uploadBase = ($release.upload_url -split '\{')[0]
    $uploadUri = "${uploadBase}?name=$([uri]::EscapeDataString($AssetName))"

    Write-Host "Uploading $AssetName ($('{0:N1}' -f ((Get-Item $ApkPath).Length / 1MB)) MB)..."
    $apkBytes = [System.IO.File]::ReadAllBytes($ApkPath)

    Invoke-RestMethod `
        -Uri $uploadUri `
        -Method Post `
        -Headers @{
            Authorization          = "Bearer $token"
            Accept                 = "application/vnd.github+json"
            "X-GitHub-Api-Version" = "2022-11-28"
            "Content-Type"         = "application/vnd.android.package-archive"
        } `
        -Body $apkBytes | Out-Null
}

function Get-AndroidSdkDir {
    param([string]$RepoRoot)
    if ($env:ANDROID_HOME -and (Test-Path $env:ANDROID_HOME)) { return $env:ANDROID_HOME }
    if ($env:ANDROID_SDK_ROOT -and (Test-Path $env:ANDROID_SDK_ROOT)) { return $env:ANDROID_SDK_ROOT }
    $props = Join-Path $RepoRoot "local.properties"
    if (Test-Path $props) {
        $line = Select-String -Path $props -Pattern '^\s*sdk\.dir\s*=\s*(.+)\s*$' | Select-Object -First 1
        if ($line) {
            $sdk = $line.Matches[0].Groups[1].Value.Trim().Trim('"')
            $sdk = $sdk -replace '\\\\', '\' -replace '\\:', ':'
            if (Test-Path $sdk) { return $sdk }
        }
    }
    $fallback = Join-Path $env:LOCALAPPDATA "Android\Sdk"
    if (Test-Path $fallback) { return $fallback }
    return $null
}

function Get-ApkSigner {
    param([string]$RepoRoot)
    $sdk = Get-AndroidSdkDir -RepoRoot $RepoRoot
    if (-not $sdk) {
        throw "Cannot perform an incremental release: Android SDK not found, so the signing certificate cannot be checked."
    }
    $tools = Get-ChildItem -Path (Join-Path $sdk "build-tools") -Directory -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending |
        Select-Object -First 1
    if (-not $tools) {
        throw "Cannot perform an incremental release: no build-tools under $sdk."
    }
    $exe = Join-Path $tools.FullName "apksigner.bat"
    if (-not (Test-Path $exe)) {
        throw "Cannot perform an incremental release: apksigner not found in $($tools.FullName)."
    }
    return $exe
}

function Invoke-ApkSignerOutput {
    param(
        [string]$Apksigner,
        [string[]]$SignerArgs
    )
    $quoted = foreach ($arg in $SignerArgs) {
        if ($arg -match '[\s"]') { '"' + ($arg -replace '"', '\"') + '"' } else { $arg }
    }
    $line = '"' + $Apksigner + '" ' + ($quoted -join ' ')
    return (cmd /c $line 2>&1 | Out-String)
}

function Get-SignerSha256 {
    param(
        [string]$Apk,
        [string]$Apksigner,
        [string]$Label
    )
    $out = Invoke-ApkSignerOutput -Apksigner $Apksigner -SignerArgs @("verify", "--print-certs", $Apk)
    if ($LASTEXITCODE -ne 0) {
        throw "Cannot perform an incremental release: could not read the signing certificate of $Label."
    }
    $found = [regex]::Matches($out, "certificate SHA-256 digest:\s*([0-9a-fA-F]+)")
    if ($found.Count -eq 0) {
        throw "Cannot perform an incremental release: could not read the signing certificate of $Label."
    }
    return (($found | ForEach-Object { $_.Groups[1].Value.ToLowerInvariant() } | Sort-Object) -join ",")
}

function Assert-SignatureSchemes {
    param(
        [string]$Apk,
        [string]$Apksigner
    )
    # Default verify hides v1 when minSdk is 24 or higher and v2 is present.
    # --min-sdk-version 23 still accepts this APK's SHA-256 JAR signature.
    $out = Invoke-ApkSignerOutput -Apksigner $Apksigner -SignerArgs @("verify", "--verbose", "--min-sdk-version", "23", $Apk)
    if ($LASTEXITCODE -ne 0) {
        throw "Cannot perform an incremental release: apksigner could not verify max-auto.apk."
    }
    foreach ($scheme in @("v1", "v2", "v3")) {
        if ($out -notmatch "Verified using $scheme scheme[^:]*:\s*true") {
            throw "Cannot perform an incremental release: max-auto.apk is missing the $scheme signature. The head unit cannot read an update without v1, v2, and v3."
        }
    }
}

function Get-NewestMaxTag {
    param([string]$Repo)
    $raw = gh release list --repo $Repo --limit 100 --json tagName,isDraft
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($raw)) {
        throw "Cannot perform an incremental release: could not list GitHub releases."
    }
    $bestTag = $null
    $bestKey = -1L
    foreach ($rel in ($raw | ConvertFrom-Json)) {
        if ($rel.isDraft) { continue }
        $tag = [string]$rel.tagName
        $parsed = [regex]::Match($tag, '^max-auto-v(\d+)\.(\d+)\.(\d+)$')
        if (-not $parsed.Success) { continue }
        $key = ([int64]$parsed.Groups[1].Value * 1000000) + ([int64]$parsed.Groups[2].Value * 1000) + [int64]$parsed.Groups[3].Value
        if ($key -gt $bestKey) {
            $bestKey = $key
            $bestTag = $tag
        }
    }
    if (-not $bestTag) {
        throw "Cannot perform an incremental release: no published max-auto-v release to increment."
    }
    $view = gh release view $bestTag --repo $Repo --json assets | ConvertFrom-Json
    if ($LASTEXITCODE -ne 0) {
        throw "Cannot perform an incremental release: could not read assets for $bestTag."
    }
    $names = @($view.assets | ForEach-Object { $_.name })
    if ($names -notcontains $MaxAssetName) {
        throw "Cannot perform an incremental release: $bestTag has no $MaxAssetName asset."
    }
    return $bestTag
}

function Assert-MaxIncrementalRelease {
    param(
        [string]$RepoRoot,
        [string]$Repo,
        [string]$Version,
        [string]$ApkPath,
        [string]$Branch
    )

    $current = (git branch --show-current).Trim()
    if ($current -ne $Branch) {
        throw "Cannot perform an incremental release: current branch is '$current'. Max Auto releases are cut from $Branch."
    }
    $signingProps = Join-Path $RepoRoot "headunit-signing.properties"
    if (-not (Test-Path $signingProps)) {
        throw "Cannot perform an incremental release: headunit-signing.properties is missing, so this APK would not be signed with the Max Auto platform key."
    }

    $gradlePath = Join-Path $RepoRoot "app\build.gradle.kts"
    $gradle = Get-Content -Path $gradlePath -Raw
    $versionMatch = [regex]::Match($gradle, 'versionName\s*=\s*"([^"]+)"')
    if (-not $versionMatch.Success -or $versionMatch.Groups[1].Value -ne $Version) {
        $found = if ($versionMatch.Success) { $versionMatch.Groups[1].Value } else { "(missing)" }
        throw "Cannot perform an incremental release: app/build.gradle.kts versionName is '$found', expected '$Version'."
    }

    if (-not $env:JAVA_HOME) {
        $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
    }
    $env:Path = "$env:JAVA_HOME\bin;" + $env:Path

    $prevTag = Get-NewestMaxTag -Repo $Repo
    $prevVersion = [regex]::Match($prevTag, '^max-auto-v(\d+)\.(\d+)\.(\d+)$')
    if (-not $prevVersion.Success) {
        throw "Cannot perform an incremental release: published tag '$prevTag' is not max-auto-vMAJOR.MINOR.PATCH."
    }
    $expected = "{0}.{1}.{2}" -f $prevVersion.Groups[1].Value, $prevVersion.Groups[2].Value, ([int]$prevVersion.Groups[3].Value + 1)
    if ($Version -ne $expected) {
        $published = "{0}.{1}.{2}" -f $prevVersion.Groups[1].Value, $prevVersion.Groups[2].Value, $prevVersion.Groups[3].Value
        throw "Cannot perform an incremental release: next version must be $expected, one patch above $published."
    }

    git fetch origin "+refs/tags/${prevTag}:refs/tags/${prevTag}"
    if ($LASTEXITCODE -ne 0) {
        throw "Cannot perform an incremental release: could not fetch tag $prevTag."
    }
    git merge-base --is-ancestor $prevTag HEAD
    if ($LASTEXITCODE -ne 0) {
        throw "Cannot perform an incremental release: $prevTag is not in the history of $Branch."
    }

    $prevDir = Join-Path $env:TEMP ("max-auto-prev-" + [guid]::NewGuid().ToString("n"))
    New-Item -ItemType Directory -Path $prevDir | Out-Null
    try {
        gh release download $prevTag --repo $Repo --pattern $MaxAssetName --dir $prevDir --clobber
        if ($LASTEXITCODE -ne 0) {
            throw "Cannot perform an incremental release: could not download $MaxAssetName from $prevTag."
        }
        $prevApk = Join-Path $prevDir $MaxAssetName
        $apksigner = Get-ApkSigner -RepoRoot $RepoRoot
        $publishedCert = Get-SignerSha256 -Apk $prevApk -Apksigner $apksigner -Label "the published Max Auto APK ($prevTag)"
        $nextCert = Get-SignerSha256 -Apk $ApkPath -Apksigner $apksigner -Label "max-auto.apk"
        if ($publishedCert -ne $nextCert) {
            throw "Cannot perform an incremental release: the signing certificate does not match the published Max Auto APK ($prevTag). Published $publishedCert. This APK $nextCert."
        }
        Assert-SignatureSchemes -Apk $ApkPath -Apksigner $apksigner
        Write-Host "Incremental release checks passed: $prevTag -> max-auto-v$Version, same signer, v1+v2+v3."
    } finally {
        Remove-Item -Path $prevDir -Recurse -Force -ErrorAction SilentlyContinue
    }
}

if ($Max) { $Branch = $MaxBranch }

Set-Location $RepoRoot

$assetName = if ($Max) { $MaxAssetName } else { $MixAssetName }
$apkPath = Join-Path $RepoRoot $assetName
if (-not (Test-Path $apkPath)) {
    throw "$assetName not found - run the local-apk build steps first."
}

if (-not (Test-Path $NotesFile)) {
    throw "Release notes file not found: $NotesFile"
}

$ghOnPath = Add-GhToPath
if ($Max) {
    if (-not $ghOnPath -or -not (Test-GhAuthenticated)) {
        throw "Cannot perform an incremental release: gh is not authenticated, so the published Max Auto certificate cannot be checked."
    }
    Assert-MaxIncrementalRelease -RepoRoot $RepoRoot -Repo $Repo -Version $Version -ApkPath $apkPath -Branch $Branch
}

# Stage everything; gitignore excludes *.apk and *.jks
git add -A
git reset $MixAssetName 2>$null
git reset $MaxAssetName 2>$null
git reset app/mixauto-release.jks 2>$null

$pending = git status --porcelain
if ($pending) {
    git commit -m $CommitMessage
    if ($LASTEXITCODE -ne 0) { throw "git commit failed" }
} else {
    Write-Host "Nothing to commit - pushing existing HEAD and uploading APK."
}

git push origin $Branch
if ($LASTEXITCODE -ne 0) { throw "git push failed" }

if ($Max) {
    $tag = "max-auto-v$Version"
    $title = "Max Auto v$Version (head unit)"
    if ($ghOnPath -and (Test-GhAuthenticated)) {
        Publish-ReleaseViaGh -Tag $tag -ApkPath $apkPath -Repo $Repo -NotesFile $NotesFile -Title $title -Target $Branch -NotLatest -Draft:$Draft
    } else {
        Publish-ReleaseViaApi -Tag $tag -ApkPath $apkPath -Repo $Repo -NotesFile $NotesFile -Title $title -AssetName $assetName -Target $Branch -NotLatest -Draft:$Draft
    }
    Write-Host ""
    Write-Host "Published $title."
    Write-Host "Download: https://github.com/$Repo/releases/download/$tag/$assetName"
} else {
    if ($ghOnPath -and (Test-GhAuthenticated)) {
        Publish-ReleaseViaGh -Tag $Version -ApkPath $apkPath -Repo $Repo -NotesFile $NotesFile -Title "Mix Auto v$Version" -Draft:$Draft
    } else {
        Publish-ReleaseViaApi -Tag $Version -ApkPath $apkPath -Repo $Repo -NotesFile $NotesFile -Title "Mix Auto v$Version" -AssetName $assetName -Draft:$Draft
    }
    Write-Host ""
    Write-Host "Published Mix Auto v$Version to GitHub Releases."
    Write-Host "Download: https://github.com/$Repo/releases/latest/download/mix-auto.apk"
}
