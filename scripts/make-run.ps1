[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [int]$HostPort,
    [Parameter(Mandatory = $true)]
    [string]$ContainerName,
    [Parameter(Mandatory = $true)]
    [string]$ImageName
)

$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$dataRoot = (Resolve-Path (Join-Path $projectRoot 'data')).Path.Replace('\', '/')
$containerStarted = $false

function Invoke-DockerChecked {
    param([string[]]$Arguments)
    & docker @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "Docker command failed with exit code $LASTEXITCODE."
    }
}

function Invoke-SampleRequest {
    param(
        [string]$Endpoint,
        [string]$RequestFile,
        [switch]$WaitForApplication
    )

    Write-Output "=== POST $Endpoint ==="
    $dockerArguments = @(
        'run',
        '--rm',
        '--network',
        "container:$ContainerName",
        '--mount',
        "type=bind,source=$dataRoot,target=/requests,readonly",
        'curlimages/curl:8.12.1',
        '--silent',
        '--show-error',
        '--fail-with-body'
    )

    if ($WaitForApplication) {
        $dockerArguments += @(
            '--retry',
            '30',
            '--retry-connrefused',
            '--retry-delay',
            '1',
            '--retry-max-time',
            '60'
        )
    }

    $dockerArguments += @(
        '-H',
        'Content-Type: application/json',
        '--data-binary',
        "@/requests/$RequestFile",
        "http://127.0.0.1:8080$Endpoint"
    )

    & docker @dockerArguments
    if ($LASTEXITCODE -ne 0) {
        throw "Request to $Endpoint failed with exit code $LASTEXITCODE."
    }
}

try {
    Invoke-DockerChecked -Arguments @('build', '--tag', $ImageName, $projectRoot)

    & docker rm --force $ContainerName 2>$null | Out-Null

    Invoke-DockerChecked -Arguments @(
        'run',
        '--detach',
        '--name',
        $ContainerName,
        '--publish',
        "${HostPort}:8080",
        $ImageName
    )

    $containerStarted = $true

    Invoke-SampleRequest -Endpoint '/price' -RequestFile 'sample-price.json' -WaitForApplication
    Invoke-SampleRequest -Endpoint '/risk' -RequestFile 'sample-risk.json'
    Invoke-SampleRequest -Endpoint '/yield' -RequestFile 'sample-yield.json'
    Invoke-SampleRequest -Endpoint '/elasticity' -RequestFile 'sample-elasticity.json'
    Invoke-SampleRequest -Endpoint '/price/batch' -RequestFile 'sample-batch.json'

    Write-Output '=== Recorded JMH benchmark summary ==='
    Get-Content -Raw -LiteralPath (Join-Path $projectRoot 'data/benchmark-summary.txt')
}
finally {
    if ($containerStarted) {
        & docker rm --force $ContainerName
        if ($LASTEXITCODE -ne 0) {
            Write-Warning "Could not remove container $ContainerName."
        }
    }
}
