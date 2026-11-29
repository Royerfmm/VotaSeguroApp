<#
.SYNOPSIS
  Runs terraform init for one environment with the state bucket of its lab.

.DESCRIPTION
  The state bucket is named votaseguro-<env>-tfstate-<account_id>; the account id comes from the AWS profile
  of that lab, so the QA state can never be initialized against the PROD lab by mistake.

.EXAMPLE
  .\infra\scripts\terraform-init.ps1 -Environment qa
#>
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("qa", "prod")]
    [string]$Environment,

    [string]$AwsProfile = "votaseguro-$Environment"
)

$ErrorActionPreference = "Stop"

$env:AWS_PROFILE = $AwsProfile
$account = aws sts get-caller-identity --query Account --output text
if ($LASTEXITCODE -ne 0) { throw "The credentials of [$AwsProfile] are not valid or have expired." }

$directory = Join-Path $PSScriptRoot "..\terraform\environments\$Environment"
terraform -chdir="$directory" init -reconfigure -backend-config="bucket=votaseguro-$Environment-tfstate-$account"
