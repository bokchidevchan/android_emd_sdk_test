import { Injectable, NotFoundException } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';
import { DeviceStatus } from '@prisma/client';
import { CreateDeviceDto, UpdateDeviceDto, DeviceQueryDto } from './dto/device.dto';

@Injectable()
export class DevicesService {
  constructor(private readonly prisma: PrismaService) {}

  async create(dto: CreateDeviceDto) {
    return this.prisma.device.create({
      data: {
        deviceId: dto.deviceId,
        name: dto.name,
        model: dto.model,
        manufacturer: dto.manufacturer,
        osVersion: dto.osVersion,
        sdkVersion: dto.sdkVersion,
        serialNumber: dto.serialNumber,
        status: DeviceStatus.PENDING,
      },
    });
  }

  async findAll(query: DeviceQueryDto) {
    const { status, groupId, search, page = 1, limit = 20 } = query;

    const where: any = {};

    if (status) {
      where.status = status;
    }

    if (groupId) {
      where.groupId = groupId;
    }

    if (search) {
      where.OR = [
        { name: { contains: search, mode: 'insensitive' } },
        { deviceId: { contains: search, mode: 'insensitive' } },
        { model: { contains: search, mode: 'insensitive' } },
      ];
    }

    const [devices, total] = await Promise.all([
      this.prisma.device.findMany({
        where,
        include: {
          group: true,
          policy: true,
        },
        skip: (page - 1) * limit,
        take: limit,
        orderBy: { updatedAt: 'desc' },
      }),
      this.prisma.device.count({ where }),
    ]);

    return {
      data: devices,
      meta: {
        total,
        page,
        limit,
        totalPages: Math.ceil(total / limit),
      },
    };
  }

  async findOne(id: string) {
    const device = await this.prisma.device.findUnique({
      where: { id },
      include: {
        group: true,
        policy: true,
        telemetry: {
          take: 10,
          orderBy: { timestamp: 'desc' },
        },
        commands: {
          take: 10,
          orderBy: { createdAt: 'desc' },
        },
      },
    });

    if (!device) {
      throw new NotFoundException(`Device with ID ${id} not found`);
    }

    return device;
  }

  async findByDeviceId(deviceId: string) {
    return this.prisma.device.findUnique({
      where: { deviceId },
    });
  }

  async update(id: string, dto: UpdateDeviceDto) {
    await this.findOne(id);

    return this.prisma.device.update({
      where: { id },
      data: dto,
    });
  }

  async delete(id: string) {
    await this.findOne(id);

    return this.prisma.device.delete({
      where: { id },
    });
  }

  async updateStatus(id: string, status: DeviceStatus) {
    return this.prisma.device.update({
      where: { id },
      data: {
        status,
        ...(status === DeviceStatus.ACTIVE && { enrolledAt: new Date() }),
      },
    });
  }

  async updateLastSeen(id: string) {
    return this.prisma.device.update({
      where: { id },
      data: { lastSeenAt: new Date() },
    });
  }

  async setDeviceOffline(deviceId: string) {
    const device = await this.findByDeviceId(deviceId);
    if (device && device.status === DeviceStatus.ACTIVE) {
      return this.prisma.device.update({
        where: { id: device.id },
        data: { status: DeviceStatus.OFFLINE },
      });
    }
  }

  async assignToGroup(id: string, groupId: string) {
    return this.prisma.device.update({
      where: { id },
      data: { groupId },
    });
  }

  async assignPolicy(id: string, policyId: string) {
    return this.prisma.device.update({
      where: { id },
      data: { currentPolicyId: policyId },
    });
  }

  async getOnlineDeviceCount() {
    return this.prisma.device.count({
      where: { status: DeviceStatus.ACTIVE },
    });
  }

  async getDeviceStats() {
    const [total, active, offline, pending] = await Promise.all([
      this.prisma.device.count(),
      this.prisma.device.count({ where: { status: DeviceStatus.ACTIVE } }),
      this.prisma.device.count({ where: { status: DeviceStatus.OFFLINE } }),
      this.prisma.device.count({ where: { status: DeviceStatus.PENDING } }),
    ]);

    return { total, active, offline, pending };
  }
}
