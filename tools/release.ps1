param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^\d+\.\d+\.\d+$')]
    [string]$Version,
    [switch]$CreateKeystore,
    [switch]$SkipPublish,
    [string]$KeystoreDirectory = (Join-Path $env:USERPROFILE '.atril')
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$keystore = Join-Path $KeystoreDirectory 'atril-release.p12'
$passwordFile = Join-Path $KeystoreDirectory 'atril-release.password'
$alias = 'atril'
$output = Join-Path $root "artifacts\release\$Version"
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }

function Find-JavaHome {
    $jdk = Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory -Filter 'jdk-21*' -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending | Select-Object -First 1
    if (-not $jdk) { throw 'Falta el JDK 21 en C:\Program Files\Eclipse Adoptium.' }
    return $jdk.FullName
}

function New-KeystorePassword {
    $bytes = New-Object byte[] 32
    $random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

function Invoke-Checked([string]$Description, [scriptblock]$Command) {
    $ErrorActionPreference = 'Continue'
    & $Command
    if ($LASTEXITCODE -ne 0) { throw "$Description falló (código $LASTEXITCODE)." }
}

if (-not $SkipPublish) {
    if (Invoke-Checked 'git status' { git -C $root status --porcelain }) { throw 'Hay cambios sin commitear: el release sale de un árbol limpio.' }
    Invoke-Checked 'git fetch' { git -C $root fetch --quiet origin main --tags }
    if ((git -C $root rev-parse HEAD) -ne (git -C $root rev-parse origin/main)) {
        throw 'El release sale de main actualizado: HEAD tiene que ser igual a origin/main.'
    }
}

if (-not (Test-Path $keystore)) {
    if (-not $CreateKeystore) {
        throw "No existe la keystore $keystore. Corré el script una sola vez con -CreateKeystore y guardá el backup."
    }
    New-Item -ItemType Directory -Force $KeystoreDirectory | Out-Null
    $env:ATRIL_KEYSTORE_PASSWORD = New-KeystorePassword
    $keytool = Join-Path (Find-JavaHome) 'bin\keytool.exe'
    Invoke-Checked 'keytool' {
        & $keytool -genkeypair -alias $alias -keyalg RSA -keysize 4096 -validity 36500 -storetype PKCS12 `
            -keystore $keystore -storepass:env ATRIL_KEYSTORE_PASSWORD -keypass:env ATRIL_KEYSTORE_PASSWORD -dname 'CN=Atril'
    }
    ConvertTo-SecureString $env:ATRIL_KEYSTORE_PASSWORD -AsPlainText -Force | ConvertFrom-SecureString |
        Set-Content -Path $passwordFile -Encoding ascii
    Set-Clipboard -Value $env:ATRIL_KEYSTORE_PASSWORD
    Remove-Item Env:ATRIL_KEYSTORE_PASSWORD
    Write-Host "Keystore creada en $keystore. La contraseña quedó en el portapapeles: guardala junto con una copia de la keystore antes de seguir."
}

if (-not (Test-Path $passwordFile)) { throw "Falta $passwordFile con la contraseña cifrada de la keystore." }

Push-Location (Join-Path $root 'web')
try {
    $env:ATRIL_VERSION = $Version
    Invoke-Checked 'npm ci' { npm.cmd ci --no-audit --no-fund }
    Invoke-Checked 'El build del cliente web' { npm.cmd run build }
}
finally {
    Remove-Item Env:ATRIL_VERSION -ErrorAction SilentlyContinue
    Pop-Location
}
if (-not (Test-Path (Join-Path $root 'web\dist\index.html'))) { throw 'Falta web\dist\index.html: el host saldría sin el cliente web.' }

try {
    $env:ATRIL_KEYSTORE = $keystore
    $env:ATRIL_KEY_ALIAS = $alias
    $secure = Get-Content $passwordFile | ConvertTo-SecureString
    $env:ATRIL_KEYSTORE_PASSWORD = [System.Net.NetworkCredential]::new('', $secure).Password
    $env:ANDROID_HOME = $sdk

    if (Test-Path $output) { Remove-Item $output -Recurse -Force }
    New-Item -ItemType Directory -Force $output | Out-Null

    Push-Location (Join-Path $root 'android')
    try {
        Invoke-Checked 'El build del APK' { .\gradlew.bat --no-configuration-cache --console=plain clean :app:assembleRelease "-Patril.version=$Version" }
    }
    finally {
        Pop-Location
        Remove-Item Env:ATRIL_KEYSTORE_PASSWORD, Env:ATRIL_KEYSTORE, Env:ATRIL_KEY_ALIAS -ErrorAction SilentlyContinue
    }

    $apk = Join-Path $output "atril-$Version.apk"
    Copy-Item (Join-Path $root 'android\app\build\outputs\apk\release\app-release.apk') $apk
    $buildTools = Get-ChildItem (Join-Path $sdk 'build-tools') -Directory | Sort-Object { [version]($_.Name -replace '[^\d.].*$', '') } -Descending | Select-Object -First 1
    $env:JAVA_HOME = Find-JavaHome
    Invoke-Checked 'La verificación de la firma' { & (Join-Path $buildTools.FullName 'apksigner.bat') verify --print-certs $apk }

    & (Join-Path $root 'desktop\tools\pack.ps1') -Version $Version
    foreach ($rid in @('win-x64', 'win-x86')) {
        $packages = Join-Path $root "artifacts\desktop\$rid"
        Copy-Item (Join-Path $packages "Atril-$rid-Setup.exe") (Join-Path $output "Atril-$Version-$rid-Setup.exe")
        Copy-Item (Join-Path $packages "Atril-$rid-Portable.zip") (Join-Path $output "Atril-$Version-$rid-Portable.zip")
    }

    $files = Get-ChildItem $output -File | Sort-Object Name
    $sums = $files | ForEach-Object { '{0}  {1}' -f (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant(), $_.Name }
    $sumsFile = Join-Path $output 'SHA256SUMS.txt'
    [System.IO.File]::WriteAllLines($sumsFile, [string[]]$sums)

    $notes = Join-Path ([System.IO.Path]::GetTempPath()) "atril-$Version-notes.md"
    $notesText = @"
Atril ${Version}: la diapositiva actual, la siguiente y las notas de PowerPoint en un iPad, en una tablet Android o en un navegador de la misma red.

**Notebook (Windows 10 u 11):** instalá ``Atril-$Version-win-x64-Setup.exe`` (o ``win-x86`` si Windows es de 32 bits); si ya tenés Atril, se instala encima. Si aparece "Windows protegió tu PC", tocá "Más información" y "Ejecutar de todas formas". Aceptá el aviso de Atril y el permiso de Windows para el firewall.

**iPad (iPadOS 16.4 o superior):** en la notebook, "Conectar" y "iPad o navegador". Escaneá el código con la Cámara del iPad, abrilo en Safari y seguí los pasos: "Compartir", "Agregar a inicio" y el código de 6 dígitos. Si el iPad ya tenía Atril, toma la versión nueva solo cuando se reconecta a la notebook (desde la 0.3.0; para pasar desde la 0.2.0, cerralo una vez desde la lista de apps abiertas y abrilo de nuevo).

**Tablet o celular Android (Android 7 o superior):** instalá ``atril-$Version.apk`` encima de la versión anterior y permití instalar apps de esa fuente. En la notebook, "Conectar" y "App de Android".

**Verificación:** ``SHA256SUMS.txt`` tiene el SHA-256 de cada archivo.

Falta probar en la iglesia con PowerPoint real: la checklist C de ``docs/testing.md`` y ``Atril.exe --self-test``.
"@
    [System.IO.File]::WriteAllText($notes, $notesText, (New-Object System.Text.UTF8Encoding($false)))

    if (-not $SkipPublish) {
        Remove-Item Env:GH_TOKEN, Env:GITHUB_TOKEN -ErrorAction SilentlyContinue
        $tag = "v$Version"
        git -C $root rev-parse -q --verify "refs/tags/$tag" | Out-Null
        if ($LASTEXITCODE -ne 0) {
            Invoke-Checked 'git tag' { git -C $root tag -a $tag -m "Atril $Version" }
        }
        if (-not (Invoke-Checked 'git ls-remote' { git -C $root ls-remote --tags origin "refs/tags/$tag" })) {
            Invoke-Checked 'git push del tag' { git -C $root push origin $tag }
        }
        $assets = @($files | ForEach-Object { $_.FullName }) + $sumsFile
        $published = @(Invoke-Checked 'gh release list' { gh release list --limit 100 --json tagName --jq '.[].tagName' })
        if ($published -contains $tag) {
            Invoke-Checked 'gh release upload' { gh release upload $tag @assets --clobber }
        }
        else {
            Invoke-Checked 'gh release create' {
                gh release create $tag @assets --title "Atril $Version" --notes-file $notes --prerelease --verify-tag
            }
        }
    }

    Get-ChildItem $output -File | Select-Object Name, @{ Name = 'MB'; Expression = { [math]::Round($_.Length / 1MB, 1) } }
}
finally {
    Remove-Item Env:ATRIL_KEYSTORE_PASSWORD, Env:ATRIL_KEYSTORE, Env:ATRIL_KEY_ALIAS -ErrorAction SilentlyContinue
}
