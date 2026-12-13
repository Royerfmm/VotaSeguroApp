# One Amazon RDS instance per microservice (database per service): PostgreSQL or MySQL, single AZ, in the
# private data subnets. Only the application hosts and the bastion can reach them. The credentials are the ones
# of the secrets module, so the services keep reading them from Secrets Manager.

locals {
  tags = merge(var.tags, { Component = "rds" })

  engines = {
    postgres = { version = var.postgres_version, port = 5432 }
    mysql    = { version = var.mysql_version, port = 3306 }
  }
  ports = toset([for db in var.databases : tostring(local.engines[db.engine].port)])
}

resource "aws_db_subnet_group" "this" {
  name        = "${var.name_prefix}-rds"
  description = "Private data subnets of ${var.name_prefix}"
  subnet_ids  = var.subnet_ids

  tags = merge(local.tags, { Name = "${var.name_prefix}-rds" })
}

resource "aws_security_group" "rds" {
  name        = "${var.name_prefix}-rds-sg"
  description = "RDS databases: reachable from the application hosts and the bastion only"
  vpc_id      = var.vpc_id

  tags = merge(local.tags, { Name = "${var.name_prefix}-rds-sg" })
}

resource "aws_vpc_security_group_ingress_rule" "from_clients" {
  for_each = {
    for pair in setproduct(local.ports, keys(var.client_security_group_ids)) :
    "${pair[1]}-${pair[0]}" => { port = tonumber(pair[0]), source = var.client_security_group_ids[pair[1]] }
  }

  security_group_id            = aws_security_group.rds.id
  description                  = "Port ${each.value.port} from ${split("-", each.key)[0]}"
  ip_protocol                  = "tcp"
  from_port                    = each.value.port
  to_port                      = each.value.port
  referenced_security_group_id = each.value.source
}

resource "aws_db_instance" "this" {
  for_each = var.databases

  identifier     = "${var.name_prefix}-${each.key}"
  engine         = each.value.engine
  engine_version = local.engines[each.value.engine].version
  instance_class = var.instance_class

  db_name  = each.value.database
  username = each.value.username
  password = var.passwords[each.key]
  port     = local.engines[each.value.engine].port

  # AWS Academy: gp2 storage and no Multi-AZ.
  allocated_storage = var.allocated_storage
  storage_type      = "gp2"
  storage_encrypted = true
  multi_az          = false

  db_subnet_group_name   = aws_db_subnet_group.this.name
  vpc_security_group_ids = [aws_security_group.rds.id]
  publicly_accessible    = false

  backup_retention_period    = var.backup_retention_days
  backup_window              = "07:00-08:00"
  maintenance_window         = "sun:08:30-sun:09:30"
  auto_minor_version_upgrade = true
  apply_immediately          = true

  deletion_protection       = var.deletion_protection
  skip_final_snapshot       = !var.final_snapshot
  final_snapshot_identifier = var.final_snapshot ? "${var.name_prefix}-${each.key}-final" : null
  copy_tags_to_snapshot     = true

  tags = merge(local.tags, { Name = "${var.name_prefix}-${each.key}", Service = each.key })
}
