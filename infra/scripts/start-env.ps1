<#
.SYNOPSIS
  Starts again the EC2 instances of one environment stopped with stop-env.ps1.

.DESCRIPTION
  Starts the NAT, bastion, k3s server and data node first, then the workers, and finally resumes the worker
  Auto Scaling Group.

.EXAMPLE
  .\infra\scripts\start-env.ps1 -Environment qa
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

function Get-StoppedInstances([string[]]$Roles) {
    $ids = aws ec2 describe-instances --region $Region `
        --filters "Name=tag:Project,Values=VotaSeguro" "Name=tag:Environment,Values=$Environment" `
                  "Name=instance-state-name,Values=stopped" "Name=tag:Role,Values=$($Roles -join ',')" `
        --query "Reservations[].Instances[].InstanceId" --output text
    if ([string]::IsNullOrWhiteSpace($ids)) { return @() }
    return $ids -split '\s+'
}

$core = Get-StoppedInstances @("nat", "bastion", "k3s-server", "k3s-data")
if ($core.Count -gt 0) {
    aws ec2 start-instances --region $Region --instance-ids $core | Out-Null
    aws ec2 wait instance-running --region $Region --instance-ids $core
    Write-Host "Started: $($core -join ' ')"
}

$workers = Get-StoppedInstances @("k3s-worker")
if ($workers.Count -gt 0) {
    aws ec2 start-instances --region $Region --instance-ids $workers | Out-Null
    Write-Host "Started workers: $($workers -join ' ')"
}

$asg = "votaseguro-$Environment-k3s-workers"
aws autoscaling resume-processes --region $Region --auto-scaling-group-name $asg
Write-Host "Auto Scaling Group $asg resumed."
