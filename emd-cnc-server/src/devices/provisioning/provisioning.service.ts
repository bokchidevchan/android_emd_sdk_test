import { Injectable, BadRequestException } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { DeviceStatus } from '@prisma/client';
import { ProvisionDeviceDto } from './dto/provisioning.dto';

@Injectable()
export class ProvisioningService {
  constructor(private readonly prisma: PrismaService) {}

  async provisionDevice(dto: ProvisionDeviceDto) {
    // Check if device already exists
    const existingDevice = await this.prisma.device.findUnique({
      where: { deviceId: dto.deviceId },
    });

    let deviceWithPolicy;

    if (existingDevice) {
      // Update existing device
      deviceWithPolicy = await this.prisma.device.update({
        where: { id: existingDevice.id },
        data: {
          model: dto.model,
          manufacturer: dto.manufacturer,
          osVersion: dto.osVersion,
          sdkVersion: dto.sdkVersion,
          serialNumber: dto.serialNumber,
          isDeviceOwner: dto.isDeviceOwner,
          fcmToken: dto.fcmToken,
          status: DeviceStatus.ACTIVE,
          enrolledAt: new Date(),
          lastSeenAt: new Date(),
        },
        include: {
          policy: true,
        },
      });
    } else {
      // Create new device
      deviceWithPolicy = await this.prisma.device.create({
        data: {
          deviceId: dto.deviceId,
          model: dto.model,
          manufacturer: dto.manufacturer,
          osVersion: dto.osVersion,
          sdkVersion: dto.sdkVersion,
          serialNumber: dto.serialNumber,
          isDeviceOwner: dto.isDeviceOwner,
          fcmToken: dto.fcmToken,
          status: DeviceStatus.ACTIVE,
          enrolledAt: new Date(),
          lastSeenAt: new Date(),
        },
        include: {
          policy: true,
        },
      });
    }

    return {
      device: {
        id: deviceWithPolicy.id,
        deviceId: deviceWithPolicy.deviceId,
        status: deviceWithPolicy.status,
        isDeviceOwner: deviceWithPolicy.isDeviceOwner,
      },
      policy: deviceWithPolicy.policy?.config || null,
      serverTime: new Date().toISOString(),
    };
  }

  async activateDevice(id: string) {
    const device = await this.prisma.device.findUnique({
      where: { id },
    });

    if (!device) {
      throw new BadRequestException('Device not found');
    }

    if (device.status === DeviceStatus.ACTIVE) {
      throw new BadRequestException('Device is already active');
    }

    return this.prisma.device.update({
      where: { id },
      data: {
        status: DeviceStatus.ACTIVE,
        enrolledAt: new Date(),
      },
    });
  }

  async suspendDevice(id: string) {
    return this.prisma.device.update({
      where: { id },
      data: { status: DeviceStatus.SUSPENDED },
    });
  }

  async decommissionDevice(id: string) {
    return this.prisma.device.update({
      where: { id },
      data: { status: DeviceStatus.DECOMMISSIONED },
    });
  }
}
