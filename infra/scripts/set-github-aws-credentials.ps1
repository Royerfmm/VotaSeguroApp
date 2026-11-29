<#
.SYNOPSIS
  Copies the AWS Academy lab session credentials into a GitHub environment (qa or production).

.DESCRIPTION
  AWS Academy does not allow OIDC roles, so GitHub Actions uses the session credentials of each lab. They
  expire when the lab session ends (about 4 hours): run this script after every "Start Lab".

  1. In the lab, open "AWS Details" > "AWS CLI: Show" and copy the block into %USERPROFILE%\.aws\credentials
     under a profile named after the environment, for example [votaseguro-qa] or [votaseguro-prod].
  2. Run: .\infra\scripts\set-github-aws-credentials.ps1 -Environment qa

  Requires the GitHub CLI (gh) signed in with access to the repository.

.EXAMPLE
  .\infra\scripts\set-github-aws-credentials.ps1 -Environment prod
#>
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("qa", "prod")]
    [string]$Environment,

    [string]$AwsProfile = "votaseguro-$Environment",

    [string]$Repository = "Royerfmm/VotaSeguroApp",

    [string]$CredentialsFile = (Join-Path $HOME ".aws\credentials")
)

$ErrorActionPreference = "Stop"

$githubEnvironment = if ($Environment -eq "prod") { "production" } else { "qa" }

if (-not (Test-Path $CredentialsFile)) {
    throw "Credentials file not found: $CredentialsFile"
}

# Reads the keys of the requested profile from the INI file.
$values = @{}
$inProfile = $false
foreach ($line in Get-Content $CredentialsFile) {
    $trimmed = $line.Trim()
    if ($trimmed -match '^\[(.+)\]$') {
        $inProfile = ($Matches[1] -eq $AwsProfile)
        continue
    }
    if ($inProfile -and $trimmed -match '^([^=]+?)\s*=\s*(.+)$') {
        $values[$Matches[1].ToLower()] = $Matches[2]
    }
}

foreach ($key in "aws_access_key_id", "aws_secret_access_key", "aws_session_token") {
    if (-not $values.ContainsKey($key)) {
        throw "Profile [$AwsProfile] has no $key in $CredentialsFile"
    }
}

# Checks the credentials before storing them, and shows which lab (account) they belong to.
$env:AWS_ACCESS_KEY_ID = $values["aws_access_key_id"]
$env:AWS_SECRET_ACCESS_KEY = $values["aws_secret_access_key"]
$env:AWS_SESSION_TOKEN = $values["aws_session_token"]
try {
    $account = aws sts get-caller-identity --query Account --output text
    if ($LASTEXITCODE -ne 0) { throw "The credentials of [$AwsProfile] are not valid or have expired." }
}
finally {
    Remove-Item Env:AWS_ACCESS_KEY_ID, Env:AWS_SECRET_ACCESS_KEY, Env:AWS_SESSION_TOKEN -ErrorAction SilentlyContinue
}

Write-Host "Lab account $account -> GitHub environment '$githubEnvironment' of $Repository"

$values["aws_access_key_id"] | gh secret set AWS_ACCESS_KEY_ID --env $githubEnvironment --repo $Repository
$values["aws_secret_access_key"] | gh secret set AWS_SECRET_ACCESS_KEY --env $githubEnvironment --repo $Repository
$values["aws_session_token"] | gh secret set AWS_SESSION_TOKEN --env $githubEnvironment --repo $Repository

Write-Host "Done. The credentials expire when the lab session ends."
