<#
.SYNOPSIS
  Creates the GitHub environments qa and production, once.

.DESCRIPTION
  - qa: deploys without approval.
  - production: needs the approval of the reviewers (required reviewers work on public repositories) and
    only accepts deployments from the main branch.
  - Sets the ADMIN_CIDRS variable (administrator IPs allowed to SSH into the bastion) in both.

  Requires the GitHub CLI (gh) signed in as an administrator of the repository.

.EXAMPLE
  .\infra\scripts\setup-github-environments.ps1 -AdminCidrs "190.10.20.30/32"
#>
param(
    [Parameter(Mandatory = $true)]
    [string[]]$AdminCidrs,

    [string]$Repository = "Royerfmm/VotaSeguroApp",

    [string[]]$Reviewers = @("Royerfmm")
)

$ErrorActionPreference = "Stop"

function Invoke-GitHubApi([string]$Method, [string]$Path, [object]$Body) {
    $json = $Body | ConvertTo-Json -Depth 10 -Compress
    $json | gh api --method $Method $Path --input - | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "GitHub API call failed: $Method $Path" }
}

# QA: no approval.
Invoke-GitHubApi PUT "repos/$Repository/environments/qa" @{}

# PROD: required reviewers and deployments from main only.
$reviewerIds = foreach ($login in $Reviewers) {
    @{ type = "User"; id = [int64](gh api "users/$login" --jq ".id") }
}
Invoke-GitHubApi PUT "repos/$Repository/environments/production" @{
    wait_timer               = 0
    prevent_self_review      = $false
    reviewers                = @($reviewerIds)
    deployment_branch_policy = @{ protected_branches = $false; custom_branch_policies = $true }
}
Invoke-GitHubApi POST "repos/$Repository/environments/production/deployment-branch-policies" @{
    name = "main"
    type = "branch"
}

$cidrs = ConvertTo-Json @($AdminCidrs) -Compress
foreach ($environment in "qa", "production") {
    gh variable set ADMIN_CIDRS --env $environment --repo $Repository --body $cidrs
}

Write-Host "Environments ready. Now load the lab credentials with set-github-aws-credentials.ps1."
