# Builds Simple Poker with a plain JDK 21+ (no Maven/Gradle needed).
#   .\build.ps1          compile, run tests, create build\SimplePoker.jar
#   .\build.ps1 -Run     ...and start the game
#   .\build.ps1 -SkipTests
param([switch]$Run, [switch]$SkipTests)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

$classes = 'build\classes'
$testClasses = 'build\test-classes'
Remove-Item -Recurse -Force build -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $classes, $testClasses | Out-Null

$main = Get-ChildItem -Recurse src\main\java -Filter *.java | ForEach-Object FullName
javac --release 21 -encoding UTF-8 -Xlint:all -Xlint:-serial -d $classes $main
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
Copy-Item -Recurse src\main\resources\* $classes

if (-not $SkipTests) {
    $tests = Get-ChildItem -Recurse src\test\java -Filter *.java | ForEach-Object FullName
    javac --release 21 -encoding UTF-8 -cp $classes -d $testClasses $tests
    if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed' }
    java -cp "$classes;$testClasses" simplepoker.AllTests
    if ($LASTEXITCODE -ne 0) { throw 'Tests failed' }
}

jar --create --file build\SimplePoker.jar --main-class simplepoker.Main -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'jar failed' }
Write-Host 'Built build\SimplePoker.jar'

if ($Run) { java -jar build\SimplePoker.jar }
