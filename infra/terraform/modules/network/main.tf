# One VPC per environment over two availability zones, with three subnet tiers:
#   public: NAT and bastion (the only resources with a public IP)
#   app:    application hosts of the Auto Scaling Group and the internal load balancer (private)
#   data:   data host that runs the database containers (private)

locals {
  tags = merge(var.tags, { Component = "network" })

  # /20 blocks: public 0-1, app 2-3, data 4-5.
  public_cidrs = [for i in range(2) : cidrsubnet(var.vpc_cidr, 4, i)]
  app_cidrs    = [for i in range(2) : cidrsubnet(var.vpc_cidr, 4, i + 2)]
  data_cidrs   = [for i in range(2) : cidrsubnet(var.vpc_cidr, 4, i + 4)]
}

resource "aws_vpc" "this" {
  cidr_block           = var.vpc_cidr
  enable_dns_support   = true
  enable_dns_hostnames = true

  tags = merge(local.tags, { Name = "${var.name_prefix}-vpc" })
}

resource "aws_internet_gateway" "this" {
  vpc_id = aws_vpc.this.id

  tags = merge(local.tags, { Name = "${var.name_prefix}-igw" })
}

resource "aws_subnet" "public" {
  count = 2

  vpc_id                  = aws_vpc.this.id
  cidr_block              = local.public_cidrs[count.index]
  availability_zone       = var.availability_zones[count.index]
  map_public_ip_on_launch = true

  tags = merge(local.tags, { Name = "${var.name_prefix}-public-${count.index + 1}", Tier = "public" })
}

resource "aws_subnet" "app" {
  count = 2

  vpc_id            = aws_vpc.this.id
  cidr_block        = local.app_cidrs[count.index]
  availability_zone = var.availability_zones[count.index]

  tags = merge(local.tags, { Name = "${var.name_prefix}-app-${count.index + 1}", Tier = "app" })
}

resource "aws_subnet" "data" {
  count = 2

  vpc_id            = aws_vpc.this.id
  cidr_block        = local.data_cidrs[count.index]
  availability_zone = var.availability_zones[count.index]

  tags = merge(local.tags, { Name = "${var.name_prefix}-data-${count.index + 1}", Tier = "data" })
}

resource "aws_route_table" "public" {
  vpc_id = aws_vpc.this.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.this.id
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-public-rt" })
}

resource "aws_route_table_association" "public" {
  count = 2

  subnet_id      = aws_subnet.public[count.index].id
  route_table_id = aws_route_table.public.id
}

# Private subnets (app and data) share one route table whose default route goes through the NAT.
resource "aws_route_table" "private" {
  vpc_id = aws_vpc.this.id

  tags = merge(local.tags, { Name = "${var.name_prefix}-private-rt" })
}

resource "aws_route_table_association" "app" {
  count = 2

  subnet_id      = aws_subnet.app[count.index].id
  route_table_id = aws_route_table.private.id
}

resource "aws_route_table_association" "data" {
  count = 2

  subnet_id      = aws_subnet.data[count.index].id
  route_table_id = aws_route_table.private.id
}

# S3 gateway endpoint: traffic to S3 (backups, web bucket) does not go through the NAT and costs nothing.
resource "aws_vpc_endpoint" "s3" {
  vpc_id            = aws_vpc.this.id
  service_name      = "com.amazonaws.${data.aws_region.current.region}.s3"
  vpc_endpoint_type = "Gateway"
  route_table_ids   = [aws_route_table.private.id]

  tags = merge(local.tags, { Name = "${var.name_prefix}-s3-endpoint" })
}

data "aws_region" "current" {}

# ---------------------------------------------------------------------------------------------------------
# NAT option 1 (default): NAT instance. About 4 USD per month instead of about 33 USD for a NAT Gateway,
# which matters with the 50 USD credit of each AWS Academy lab.
# ---------------------------------------------------------------------------------------------------------
resource "aws_security_group" "nat" {
  count = var.nat_mode == "instance" ? 1 : 0

  name        = "${var.name_prefix}-nat-sg"
  description = "NAT instance: accepts traffic from the private subnets only"
  vpc_id      = aws_vpc.this.id

  ingress {
    description = "Traffic from the private subnets"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = concat(local.app_cidrs, local.data_cidrs)
  }

  egress {
    description = "Internet access"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-nat-sg" })
}

data "aws_default_tags" "current" {}

resource "aws_instance" "nat" {
  count = var.nat_mode == "instance" ? 1 : 0

  ami                    = var.ami_id
  instance_type          = var.nat_instance_type
  subnet_id              = aws_subnet.public[0].id
  vpc_security_group_ids = [aws_security_group.nat[0].id]
  # A NAT forwards packets that are not addressed to itself.
  source_dest_check = false

  metadata_options {
    http_tokens = "required"
  }

  root_block_device {
    volume_type = "gp3"
    volume_size = 8
    encrypted   = true
    tags        = merge(data.aws_default_tags.current.tags, local.tags, { Name = "${var.name_prefix}-nat-root" })
  }

  user_data = file("${path.module}/nat-instance.sh")
  # The script only runs on the first boot: a change replaces the instance.
  user_data_replace_on_change = true

  tags = merge(local.tags, { Name = "${var.name_prefix}-nat", Role = "nat" })
}

resource "aws_route" "private_nat_instance" {
  count = var.nat_mode == "instance" ? 1 : 0

  route_table_id         = aws_route_table.private.id
  destination_cidr_block = "0.0.0.0/0"
  network_interface_id   = aws_instance.nat[0].primary_network_interface_id
}

# ---------------------------------------------------------------------------------------------------------
# NAT option 2: managed NAT Gateway (more reliable, higher fixed cost).
# ---------------------------------------------------------------------------------------------------------
resource "aws_eip" "nat" {
  count = var.nat_mode == "gateway" ? 1 : 0

  domain = "vpc"

  tags = merge(local.tags, { Name = "${var.name_prefix}-nat-eip" })
}

resource "aws_nat_gateway" "this" {
  count = var.nat_mode == "gateway" ? 1 : 0

  allocation_id = aws_eip.nat[0].id
  subnet_id     = aws_subnet.public[0].id

  tags = merge(local.tags, { Name = "${var.name_prefix}-nat-gw" })

  depends_on = [aws_internet_gateway.this]
}

resource "aws_route" "private_nat_gateway" {
  count = var.nat_mode == "gateway" ? 1 : 0

  route_table_id         = aws_route_table.private.id
  destination_cidr_block = "0.0.0.0/0"
  nat_gateway_id         = aws_nat_gateway.this[0].id
}
