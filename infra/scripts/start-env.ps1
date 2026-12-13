<#
.SYNOPSIS
  Starts again the EC2 instances of one environment stopped with stop-env.ps1.

.DESCRIPTION
  Starts the RDS databases and the bastion first, then the ECS hosts, resumes their Auto Scaling Groups and
  starts the Fargate tools again (RabbitMQ, n8n, Mailpit, Grafana). ECS starts the microservice tasks again when
  the hosts join the cluster.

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

$prefix = "votaseguro-$Environment-"
$databases = aws rds describe-db-instances --region $Region `
    --query "DBInstances[?starts_with(DBInstanceIdentifier, '$prefix') && DBInstanceStatus=='stopped'].DBInstanceIdentifier" --output text
$databases = @($databases -split '\s+' | Where-Object { $_ })
foreach ($db in $databases) {
    aws rds start-db-instance --region $Region --db-instance-identifier $db | Out-Null
    Write-Host "Starting database $db."
}
foreach ($db in $databases) {
    aws rds wait db-instance-available --region $Region --db-instance-identifier $db
}

$core = Get-StoppedInstances @("bastion")
if ($core.Count -gt 0) {
    aws ec2 start-instances --region $Region --instance-ids $core | Out-Null
    aws ec2 wait instance-running --region $Region --instance-ids $core
    Write-Host "Started: $($core -join ' ')"
}

$workers = Get-StoppedInstances @("ecs-host")
if ($workers.Count -gt 0) {
    aws ec2 start-instances --region $Region --instance-ids $workers | Out-Null
    Write-Host "Started ECS hosts: $($workers -join ' ')"
}

$groups = aws autoscaling describe-auto-scaling-groups --region $Region `
    --query "AutoScalingGroups[?starts_with(AutoScalingGroupName, '$prefix')].AutoScalingGroupName" --output text
foreach ($asg in ($groups -split '\s+' | Where-Object { $_ })) {
    aws autoscaling resume-processes --region $Region --auto-scaling-group-name $asg
    Write-Host "Auto Scaling Group $asg resumed."
}

$cluster = "votaseguro-$Environment"
foreach ($service in @("rabbitmq", "n8n", "mailpit", "observability")) {
    aws ecs update-service --region $Region --cluster $cluster --service $service --desired-count 1 | Out-Null
    Write-Host "Fargate service $service started."
}
