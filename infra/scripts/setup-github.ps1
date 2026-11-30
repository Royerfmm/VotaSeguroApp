<#
.SYNOPSIS
  Configures the GitHub repository for the QA -> PROD flow, once.

.DESCRIPTION
  - Invites the release owner as a collaborator (write access); they must accept the invitation.
  - Creates the develop branch (QA) from main (PROD).
  - Creates the environments: qa (any branch) and production (main only).
  - Protects main: changes only through a pull request approved by the code owner (.github/CODEOWNERS),
    administrators included.
  - Sets the secret ADMIN_CIDRS (administrator IPs for the bastion) in both environments.

  Requires the GitHub CLI (gh) signed in as an administrator of the repository.

.EXAMPLE
  .\infra\scripts\setup-github.ps1 -AdminCidrs "190.10.20.30/32"
#>
param(
    [Parameter(Mandatory = $true)]
    [string[]]$AdminCidrs,

    [string]$Repository = "Royerfmm/VotaSeguroApp",

    [string]$ReleaseReviewer = "JuanGuevara90"
)

$ErrorActionPreference = "Stop"

function Invoke-GitHubApi([string]$Method, [string]$Path, [object]$Body) {
    $json = $Body | ConvertTo-Json -Depth 10 -Compress
    $json | gh api --method $Method $Path --input - | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "GitHub API call failed: $Method $Path" }
}

# 1. Release owner as collaborator (needed to be a reviewer and code owner).
Invoke-GitHubApi PUT "repos/$Repository/collaborators/$ReleaseReviewer" @{ permission = "push" }
Write-Host "Invitation sent to $ReleaseReviewer (it must be accepted)."

# 2. develop branch from main, if it does not exist yet. The branch list is read instead of asking for develop
# directly, because a 404 from gh stops Windows PowerShell 5.1 when ErrorActionPreference is Stop.
$branches = gh api "repos/$Repository/branches" --paginate --jq ".[].name"
if (-not ($branches -contains "develop")) {
    $mainSha = gh api "repos/$Repository/git/ref/heads/main" --jq ".object.sha"
    Invoke-GitHubApi POST "repos/$Repository/git/refs" @{ ref = "refs/heads/develop"; sha = $mainSha }
    Write-Host "Branch develop created."
}

# 3. Environments.
Invoke-GitHubApi PUT "repos/$Repository/environments/qa" @{}
Invoke-GitHubApi PUT "repos/$Repository/environments/production" @{
    deployment_branch_policy = @{ protected_branches = $false; custom_branch_policies = $true }
}
$policies = gh api "repos/$Repository/environments/production/deployment-branch-policies" --jq ".branch_policies[].name"
if (-not ($policies -contains "main")) {
    Invoke-GitHubApi POST "repos/$Repository/environments/production/deployment-branch-policies" @{
        name = "main"
        type = "branch"
    }
}

# 4. Protection of main.
Invoke-GitHubApi PUT "repos/$Repository/branches/main/protection" @{
    required_status_checks        = $null
    enforce_admins                = $true
    required_pull_request_reviews = @{
        required_approving_review_count = 1
        require_code_owner_reviews      = $true
        dismiss_stale_reviews           = $true
    }
    restrictions                  = $null
    allow_force_pushes            = $false
    allow_deletions               = $false
}
Write-Host "Branch main protected."

# 5. Administrator IPs, stored as a secret: the repository is public and secrets are masked in the logs.
$cidrs = ConvertTo-Json @($AdminCidrs) -Compress
foreach ($environment in "qa", "production") {
    # Sent through stdin: Windows PowerShell 5.1 drops the double quotes of the JSON in a command argument.
    $cidrs | gh secret set ADMIN_CIDRS --env $environment --repo $Repository
    if ($LASTEXITCODE -ne 0) { throw "Could not set the secret ADMIN_CIDRS in $environment" }
}

Write-Host "Done. Now load the lab credentials with set-github-aws-credentials.ps1 (qa and prod)."
