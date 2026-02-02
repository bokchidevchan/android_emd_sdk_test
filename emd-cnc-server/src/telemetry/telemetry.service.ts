import { Injectable } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';
import { ThresholdAlertService } from './alerts/threshold-alert.service';
import { IngestTelemetryDto, TelemetryQueryDto } from './dto/telemetry.dto';

@Injectable()
export class TelemetryService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly alertService: ThresholdAlertService,
  ) {}

  async ingest(dto: IngestTelemetryDto) {
    // Find device by deviceId
    const device = await this.prisma.device.findUnique({
      where: { deviceId: dto.deviceId },
    });

    if (!device) {
      throw new Error(`Device not found: ${dto.deviceId}`);
    }

    // Create telemetry record
    const telemetry = await this.prisma.telemetry.create({
      data: {
        deviceId: device.id,
        cpuUsage: dto.cpuUsage,
        ramUsage: dto.ramUsage,
        storageUsage: dto.storageUsage,
        batteryLevel: dto.batteryLevel,
        isCharging: dto.isCharging,
        batteryTemp: dto.batteryTemperature,
        networkType: dto.networkType,
        signalStrength: dto.signalStrength,
        wifiEnabled: dto.wifiEnabled,
        wifiSsid: dto.wifiSsid,
        isScreenOn: dto.isScreenOn,
        appVersion: dto.appVersion,
        timestamp: dto.timestamp ? new Date(dto.timestamp) : new Date(),
      },
    });

    // Update device last seen
    await this.prisma.device.update({
      where: { id: device.id },
      data: {
        lastSeenAt: new Date(),
        status: 'ACTIVE',
      },
    });

    // Check for threshold alerts
    await this.alertService.checkThresholds(device.id, dto);

    return telemetry;
  }

  async getDeviceTelemetry(deviceId: string, query: TelemetryQueryDto) {
    const { startDate, endDate, limit = 100 } = query;

    const where: any = { deviceId };

    if (startDate || endDate) {
      where.timestamp = {};
      if (startDate) {
        where.timestamp.gte = new Date(startDate);
      }
      if (endDate) {
        where.timestamp.lte = new Date(endDate);
      }
    }

    return this.prisma.telemetry.findMany({
      where,
      orderBy: { timestamp: 'desc' },
      take: limit,
    });
  }

  async getLatestTelemetry(deviceId: string) {
    return this.prisma.telemetry.findFirst({
      where: { deviceId },
      orderBy: { timestamp: 'desc' },
    });
  }

  async getAggregatedMetrics(deviceId: string, hours: number = 24) {
    const since = new Date(Date.now() - hours * 60 * 60 * 1000);

    const telemetry = await this.prisma.telemetry.findMany({
      where: {
        deviceId,
        timestamp: { gte: since },
      },
      orderBy: { timestamp: 'asc' },
    });

    if (telemetry.length === 0) {
      return null;
    }

    const avgCpu =
      telemetry.reduce((sum, t) => sum + (t.cpuUsage || 0), 0) /
      telemetry.length;
    const avgRam =
      telemetry.reduce((sum, t) => sum + (t.ramUsage || 0), 0) /
      telemetry.length;
    const avgBattery =
      telemetry.reduce((sum, t) => sum + (t.batteryLevel || 0), 0) /
      telemetry.length;
    const minBattery = Math.min(
      ...telemetry.map((t) => t.batteryLevel || 100),
    );
    const maxBattery = Math.max(...telemetry.map((t) => t.batteryLevel || 0));

    return {
      period: {
        start: since,
        end: new Date(),
        hours,
      },
      samples: telemetry.length,
      cpu: {
        average: avgCpu,
        max: Math.max(...telemetry.map((t) => t.cpuUsage || 0)),
      },
      ram: {
        average: avgRam,
        max: Math.max(...telemetry.map((t) => t.ramUsage || 0)),
      },
      battery: {
        average: avgBattery,
        min: minBattery,
        max: maxBattery,
      },
    };
  }

  async cleanOldTelemetry(daysToKeep: number = 30) {
    const cutoffDate = new Date(
      Date.now() - daysToKeep * 24 * 60 * 60 * 1000,
    );

    const result = await this.prisma.telemetry.deleteMany({
      where: {
        timestamp: { lt: cutoffDate },
      },
    });

    return result.count;
  }
}
