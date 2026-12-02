<#
.SYNOPSIS
  Starts again the EC2 instances of one environment stopped with stop-env.ps1.

.DESCRIPTION
  Starts the NAT, bastion and data host first, then the application hosts, and resumes their Auto Scaling Group.
  The health checks are resumed last, once the load balancer sees the hosts healthy: in PROD the group replaces
  hosts that the load balancer sees unhealthy, and a host that is still starting its containers is not healthy.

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

$core = Get-StoppedInstances @("nat", "bastion", "data-host")
if ($core.Count -gt 0) {
    aws ec2 start-instances --region $Region --instance-ids $core | Out-Null
    aws ec2 wait instance-running --region $Region --instance-ids $core
    Write-Host "Started: $($core -join ' ')"
}

$workers = Get-StoppedInstances @("app-host")
if ($workers.Count -gt 0) {
    aws ec2 start-instances --region $Region --instance-ids $workers | Out-Null
    Write-Host "Started application hosts: $($workers -join ' ')"
}

$asg = "votaseguro-$Environment-app-hosts"
aws autoscaling resume-processes --region $Region --auto-scaling-group-name $asg `
    --scaling-processes Launch Terminate AZRebalance AlarmNotification ScheduledActions

$targetGroup = aws autoscaling describe-auto-scaling-groups --region $Region --auto-scaling-group-names $asg `
    --query "AutoScalingGroups[0].TargetGroupARNs[0]" --output text
$desired = [int](aws autoscaling describe-auto-scaling-groups --region $Region --auto-scaling-group-names $asg `
    --query "AutoScalingGroups[0].DesiredCapacity" --output text)
Write-Host "Waiting for $desired healthy application hosts (up to 15 minutes)..."
for ($i = 0; $i -lt 60; $i++) {
    $healthy = aws elbv2 describe-target-health --region $Region --target-group-arn $targetGroup `
        --query "length(TargetHealthDescriptions[?TargetHealth.State=='healthy'])" --output text
    if ([int]$healthy -ge $desired) { break }
    Start-Sleep -Seconds 15
}
Write-Host "Healthy application hosts: $healthy of $desired"

aws autoscaling resume-processes --region $Region --auto-scaling-group-name $asg
Write-Host "Auto Scaling Group $asg resumed."
