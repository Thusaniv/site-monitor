# Check if mvn is available in PATH
$mvnCmd = Get-Command mvn -ErrorAction SilentlyContinue

if (-not $mvnCmd) {
    $mavenDir = Join-Path $PSScriptRoot ".maven"
    $mvnBin = Join-Path $mavenDir "bin\mvn.cmd"

    if (-not (Test-Path $mvnBin)) {
        Write-Host "Maven not found. Downloading portable Apache Maven..." -ForegroundColor Cyan
        $zipUrl = "https://archive.apache.org/dist/maven/maven-3/3.9.6/binaries/apache-maven-3.9.6-bin.zip"
        $zipFile = Join-Path $PSScriptRoot "maven.zip"
        
        Invoke-WebRequest -Uri $zipUrl -OutFile $zipFile
        Write-Host "Extracting Maven..." -ForegroundColor Cyan
        Expand-Archive -Path $zipFile -DestinationPath $PSScriptRoot -Force
        Remove-Item $zipFile

        # Rename extracted folder to .maven
        $extracted = Join-Path $PSScriptRoot "apache-maven-3.9.6"
        if (Test-Path $extracted) {
            Move-Item -Path $extracted -Destination $mavenDir -Force
        }
    }
    
    $mvn = $mvnBin
} else {
    $mvn = "mvn"
}

Write-Host "Starting 100 Site Monitor on http://localhost:8080..." -ForegroundColor Green
& $mvn clean spring-boot:run

