param(
    [Parameter(Mandatory = $true)]
    [string]$Version,
    [ValidateSet('win-x64', 'win-x86')]
    [string[]]$Runtime = @('win-x64', 'win-x86'),
    [string]$Output
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if (-not $Output) {
    $Output = Join-Path $root 'artifacts'
}

if (-not (Test-Path (Join-Path $root 'web\dist\index.html'))) {
    throw 'web\dist\index.html is missing: run npm run build in web or use tools\release.ps1'
}

$project = Join-Path $root 'desktop\src\Atril.App\Atril.App.csproj'
$icon = Join-Path $root 'desktop\src\Atril.App\atril.ico'

Push-Location $root
try {
    dotnet tool restore
    if ($LASTEXITCODE -ne 0) { throw 'dotnet tool restore failed' }

    foreach ($rid in $Runtime) {
        $publish = Join-Path $Output "publish\$rid"
        $release = Join-Path $Output "desktop\$rid"
        foreach ($directory in @($publish, $release)) {
            if (Test-Path $directory) { Remove-Item $directory -Recurse -Force }
        }

        dotnet publish $project -c Release -r $rid --self-contained true "-p:Version=$Version" -o $publish
        if ($LASTEXITCODE -ne 0) { throw "dotnet publish failed for $rid" }

        dotnet tool run vpk -- pack --packId Atril --packVersion $Version --packDir $publish --mainExe Atril.exe `
            --packTitle Atril --packAuthors Atril --icon $icon --runtime $rid --channel $rid --delta None --outputDir $release
        if ($LASTEXITCODE -ne 0) { throw "vpk pack failed for $rid" }
    }
}
finally {
    Pop-Location
}
