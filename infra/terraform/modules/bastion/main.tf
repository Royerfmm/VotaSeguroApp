# Bastion host: the only way in for administrators (SSH from their IP), as in the architecture.
# From the bastion they reach the private hosts and, through SSH tunnels, the admin consoles.

locals {
  tags = merge(var.tags, { Component = "bastion" })
}

data "aws_default_tags" "current" {}

resource "aws_security_group" "bastion" {
  name        = "${var.name_prefix}-bastion-sg"
  description = "Bastion: SSH from the administrators only"
  vpc_id      = var.vpc_id

  ingress {
    description = "SSH from the administrators"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = var.admin_cidrs
  }

  egress {
    description = "Outbound traffic"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-bastion-sg" })
}

resource "aws_instance" "bastion" {
  ami                    = var.ami_id
  instance_type          = var.instance_type
  subnet_id              = var.subnet_id
  key_name               = var.key_name
  vpc_security_group_ids = [aws_security_group.bastion.id]
  iam_instance_profile   = var.instance_profile_name

  metadata_options {
    http_tokens = "required"
  }

  root_block_device {
    volume_type = "gp3"
    volume_size = 8
    encrypted   = true
    tags        = merge(data.aws_default_tags.current.tags, local.tags, { Name = "${var.name_prefix}-bastion-root" })
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-bastion", Role = "bastion" })
}
