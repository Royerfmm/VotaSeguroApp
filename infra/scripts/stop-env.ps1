<#
.SYNOPSIS
  Stops the EC2 instances of one environment to save lab credit (the resources stay created).

.DESCRIPTION
  Suspends the Auto Scaling Groups of the ECS hosts first, so they do not replace them, stops every running
  instance tagged Project=VotaSeguro and Environment=<env>, scales the Fargate tools to zero tasks and stops the
  RDS databases (AWS starts a stopped database again by itself after 7 days). Start everything again with
  start-env.ps1.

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

$prefix = "votaseguro-$Environment-"
$groups = aws autoscaling describe-auto-scaling-groups --region $Region `
    --query "AutoScalingGroups[?starts_with(AutoScalingGroupName, '$prefix')].AutoScalingGroupName" --output text
foreach ($asg in ($groups -split '\s+' | Where-Object { $_ })) {
    aws autoscaling suspend-processes --region $Region --auto-scaling-group-name $asg `
        --scaling-processes Launch Terminate HealthCheck ReplaceUnhealthy AZRebalance AlarmNotification ScheduledActions
    Write-Host "Auto Scaling Group $asg suspended."
}

$cluster = "votaseguro-$Environment"
foreach ($service in @("rabbitmq", "n8n", "mailpit", "observability")) {
    aws ecs update-service --region $Region --cluster $cluster --service $service --desired-count 0 | Out-Null
    Write-Host "Fargate service $service stopped."
}

$databases = aws rds describe-db-instances --region $Region `
    --query "DBInstances[?starts_with(DBInstanceIdentifier, '$prefix') && DBInstanceStatus=='available'].DBInstanceIdentifier" --output text
foreach ($db in ($databases -split '\s+' | Where-Object { $_ })) {
    aws rds stop-db-instance --region $Region --db-instance-identifier $db | Out-Null
    Write-Host "Stopping database $db."
}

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
