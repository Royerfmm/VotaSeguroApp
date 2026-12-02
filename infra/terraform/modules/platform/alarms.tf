# CloudWatch alarms (PROD). They show the state of the environment in the CloudWatch console; the Auto Scaling
# Group already replaces unhealthy application hosts and AWS recovers the data host after a hardware failure.

locals {
  alarm_definitions = {
    unhealthy-app-hosts = {
      description = "An application host does not answer the load balancer health check."
      namespace   = "AWS/ApplicationELB"
      metric      = "UnHealthyHostCount"
      statistic   = "Maximum"
      threshold   = 0
      periods     = 3
      dimensions = tomap({
        LoadBalancer = module.load_balancer.arn_suffix
        TargetGroup  = module.load_balancer.target_group_arn_suffix
      })
    }
    api-5xx-errors = {
      description = "The microservices answer more than 25 server errors (5xx) in 5 minutes."
      namespace   = "AWS/ApplicationELB"
      metric      = "HTTPCode_Target_5XX_Count"
      statistic   = "Sum"
      threshold   = 25
      periods     = 1
      dimensions  = tomap({ LoadBalancer = module.load_balancer.arn_suffix })
    }
    data-host-cpu = {
      description = "The data host CPU stays above 80 percent for 15 minutes."
      namespace   = "AWS/EC2"
      metric      = "CPUUtilization"
      statistic   = "Average"
      threshold   = 80
      periods     = 3
      dimensions  = tomap({ InstanceId = module.data_host.instance_id })
    }
    data-host-status = {
      description = "The data host fails its EC2 status checks."
      namespace   = "AWS/EC2"
      metric      = "StatusCheckFailed"
      statistic   = "Maximum"
      threshold   = 0
      periods     = 2
      dimensions  = tomap({ InstanceId = module.data_host.instance_id })
    }
  }
}

resource "aws_cloudwatch_metric_alarm" "this" {
  for_each = { for name, alarm in local.alarm_definitions : name => alarm if var.safeguards.alarms }

  alarm_name          = "${local.name_prefix}-${each.key}"
  alarm_description   = each.value.description
  namespace           = each.value.namespace
  metric_name         = each.value.metric
  statistic           = each.value.statistic
  dimensions          = each.value.dimensions
  period              = 300
  evaluation_periods  = each.value.periods
  comparison_operator = "GreaterThanThreshold"
  threshold           = each.value.threshold
  treat_missing_data  = "notBreaching"

  tags = { Component = "monitoring" }
}
