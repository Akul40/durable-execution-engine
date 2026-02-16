# PowerShell script to build and run the Durable Execution Engine
$ErrorActionPreference = "Stop"

Write-Host "=== Building Durable Execution Engine ===" -ForegroundColor Cyan

# Create directories
$libDir = "lib"
$targetDir = "target\classes"

if (-not (Test-Path $libDir)) { New-Item -ItemType Directory -Path $libDir | Out-Null }
if (-not (Test-Path $targetDir)) { New-Item -ItemType Directory -Path $targetDir | Out-Null }

# Download dependencies if not present
Write-Host "`nChecking dependencies..." -ForegroundColor Yellow

$sqliteJar = Join-Path $libDir "sqlite-jdbc-3.44.1.0.jar"
$gsonJar = Join-Path $libDir "gson-2.10.1.jar"
$slf4jApiJar = Join-Path $libDir "slf4j-api-2.0.9.jar"
$slf4jSimpleJar = Join-Path $libDir "slf4j-simple-2.0.9.jar"

if (-not (Test-Path $sqliteJar)) {
    Write-Host "Downloading SQLite JDBC driver..." -ForegroundColor Yellow
    $sqliteUrl = "https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.44.1.0/sqlite-jdbc-3.44.1.0.jar"
    try {
        Invoke-WebRequest -Uri $sqliteUrl -OutFile $sqliteJar
        Write-Host "SQLite JDBC downloaded" -ForegroundColor Green
    } catch {
        Write-Host "Failed to download SQLite JDBC" -ForegroundColor Red
        exit 1
    }
} else {
    Write-Host "SQLite JDBC found" -ForegroundColor Green
}

if (-not (Test-Path $gsonJar)) {
    Write-Host "Downloading Gson..." -ForegroundColor Yellow
    $gsonUrl = "https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar"
    try {
        Invoke-WebRequest -Uri $gsonUrl -OutFile $gsonJar
        Write-Host "Gson downloaded" -ForegroundColor Green
    } catch {
        Write-Host "Failed to download Gson" -ForegroundColor Red
        exit 1
    }
} else {
    Write-Host "Gson found" -ForegroundColor Green
}

if (-not (Test-Path $slf4jApiJar)) {
    Write-Host "Downloading SLF4J API..." -ForegroundColor Yellow
    $slf4jApiUrl = "https://repo1.maven.org/maven2/org/slf4j/slf4j-api/2.0.9/slf4j-api-2.0.9.jar"
    try {
        Invoke-WebRequest -Uri $slf4jApiUrl -OutFile $slf4jApiJar
        Write-Host "SLF4J API downloaded" -ForegroundColor Green
    } catch {
        Write-Host "Failed to download SLF4J API" -ForegroundColor Red
        exit 1
    }
} else {
    Write-Host "SLF4J API found" -ForegroundColor Green
}

if (-not (Test-Path $slf4jSimpleJar)) {
    Write-Host "Downloading SLF4J Simple..." -ForegroundColor Yellow
    $slf4jSimpleUrl = "https://repo1.maven.org/maven2/org/slf4j/slf4j-simple/2.0.9/slf4j-simple-2.0.9.jar"
    try {
        Invoke-WebRequest -Uri $slf4jSimpleUrl -OutFile $slf4jSimpleJar
        Write-Host "SLF4J Simple downloaded" -ForegroundColor Green
    } catch {
        Write-Host "Failed to download SLF4J Simple" -ForegroundColor Red
        exit 1
    }
} else {
    Write-Host "SLF4J Simple found" -ForegroundColor Green
}

# Compile Java files
Write-Host "`nCompiling Java source files..." -ForegroundColor Yellow

$classpath = "$sqliteJar;$gsonJar;$slf4jApiJar;$slf4jSimpleJar"
$sourceFiles = Get-ChildItem -Path "src\main\java" -Filter "*.java" -Recurse | ForEach-Object { $_.FullName }

javac -encoding UTF-8 -cp $classpath -d $targetDir $sourceFiles

if ($LASTEXITCODE -ne 0) {
    Write-Host "Compilation failed" -ForegroundColor Red
    exit 1
}

Write-Host "Compilation successful" -ForegroundColor Green

# Run the application
Write-Host "`n=== Running Application ===" -ForegroundColor Cyan
Write-Host ""

java -cp "$targetDir;$sqliteJar;$gsonJar;$slf4jApiJar;$slf4jSimpleJar" com.durable.main.App
