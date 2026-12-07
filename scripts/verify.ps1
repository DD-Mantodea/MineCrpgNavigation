# 编译并运行导航库自检（无需 Gradle）
# 用法：pwsh -File scripts/verify.ps1

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)

$root = Split-Path -Parent $PSScriptRoot
$sources = Join-Path $root 'src\main\java'
$classes = Join-Path $root 'build\verify-classes'

$candidateJdks = @($env:JAVA_HOME, 'E:\JDK\jdk21') | Where-Object { $_ -and $_ -ne '' }

$javac = $null
$java = $null

foreach ($jdkHome in $candidateJdks) {
    $javacCandidate = Join-Path $jdkHome 'bin\javac.exe'
    $javaCandidate = Join-Path $jdkHome 'bin\java.exe'

    if ((Test-Path $javacCandidate) -and (Test-Path $javaCandidate)) {
        $javac = $javacCandidate
        $java = $javaCandidate
        break
    }
}

if (-not $javac) {
    throw 'Java 21 toolchain not found. Set JAVA_HOME to a JDK 21 installation.'
}

if (Test-Path $classes) {
    Remove-Item -Recurse -Force $classes
}

New-Item -ItemType Directory -Force $classes | Out-Null

$files = Get-ChildItem -Recurse -Filter *.java $sources | ForEach-Object { $_.FullName }

Write-Host "Compiling $($files.Count) source files with $javac"

& $javac -encoding UTF-8 -Xlint:all -d $classes $files

if ($LASTEXITCODE -ne 0) {
    throw "Compilation failed with exit code $LASTEXITCODE"
}

$suites = @(
    'com.mantodea.minecrpg.navigation.demo.NavigationSelfTest',
    'com.mantodea.minecrpg.navigation.demo.RemediationSelfTest'
)

foreach ($suite in $suites) {
    Write-Host ''
    Write-Host "Running $suite ..."

    & $java '-Dstdout.encoding=UTF-8' -cp $classes $suite

    if ($LASTEXITCODE -ne 0) {
        throw "$suite failed with exit code $LASTEXITCODE"
    }
}
