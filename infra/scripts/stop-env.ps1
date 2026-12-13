<#
.SYNOPSIS
  Stops the EC2 instances of one environment to save lab credit (the resources stay created).

.DESCRIPTION
  Suspends the Auto Scaling Group of the application hosts first, so it does not replace them, then stops every
  running instance tagged Project=VotaSeguro and Environment=<env>. Start them again with start-env.ps1.

.EXAMPLE
  .\infra\scripts\stop-env.ps1 -Environment qa
#>
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("qa", "prod")]
    [string]$Environment,

    [string]$AwsProfile = "votaseguro-$Environment",

    [string]$Region = "us-east-1"
)

$ErrorActionPreference = "Stop"
$env:AWS_PROFILE = $AwsProfile

$asg = "votaseguro-$Environment-app-hosts"
aws autoscaling suspend-processes --region $Region --auto-scaling-group-name $asg `
    --scaling-processes Launch Terminate HealthCheck ReplaceUnhealthy AZRebalance AlarmNotification ScheduledActions
Write-Host "Auto Scaling Group $asg suspended."

$ids = aws ec2 describe-instances --region $Region `
    --filters "Name=tag:Project,Values=VotaSeguro" "Name=tag:Environment,Values=$Environment" "Name=instance-state-name,Values=running" `
    --query "Reservations[].Instances[].InstanceId" --output text
if ([string]::IsNullOrWhiteSpace($ids)) {
    Write-Host "No running instances in $Environment."
    exit 0
}

aws ec2 stop-instances --region $Region --instance-ids ($ids -split '\s+') | Out-Null
Write-Host "Stopping: $ids"
Write-Host "The NAT Gateway and the load balancer are not instances: they keep running (and billing) until the environment is destroyed."
