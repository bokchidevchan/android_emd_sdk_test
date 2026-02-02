import { Injectable } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { AlertSeverity, AlertType } from '@prisma/client';
import { IngestTelemetryDto } from '../dto/telemetry.dto';

interface AlertThreshold {
  type: AlertType;
  severity: AlertSeverity;
  check: (telemetry: IngestTelemetryDto) => boolean;
  title: string;
  getMessage: (telemetry: IngestTelemetryDto) => string;
}

@Injectable()
export class ThresholdAlertService {
  private readonly thresholds: AlertThreshold[] = [
    {
      type: AlertType.LOW_BATTERY,
      severity: AlertSeverity.WARNING,
      check: (t) => (t.batteryLevel ?? 100) < 20 && !t.isCharging,
      title: 'Low Battery',
      getMessage: (t) => `Battery level is at ${t.batteryLevel}%`,
    },
    {
      type: AlertType.LOW_BATTERY,
      severity: AlertSeverity.CRITICAL,
      check: (t) => (t.batteryLevel ?? 100) < 10 && !t.isCharging,
      title: 'Critical Battery',
      getMessage: (t) => `Battery level is critically low at ${t.batteryLevel}%`,
    },
    {
      type: AlertType.LOW_STORAGE,
      severity: AlertSeverity.WARNING,
      check: (t) => (t.storageUsage ?? 0) > 85,
      title: 'Low Storage',
      getMessage: (t) => `Storage usage is at ${t.storageUsage?.toFixed(1)}%`,
    },
    {
      type: AlertType.LOW_STORAGE,
      severity: AlertSeverity.CRITICAL,
      check: (t) => (t.storageUsage ?? 0) > 95,
      title: 'Critical Storage',
      getMessage: (t) =>
        `Storage is almost full at ${t.storageUsage?.toFixed(1)}%`,
    },
    {
      type: AlertType.HIGH_MEMORY,
      severity: AlertSeverity.WARNING,
      check: (t) => (t.ramUsage ?? 0) > 90,
      title: 'High Memory Usage',
      getMessage: (t) => `RAM usage is at ${t.ramUsage?.toFixed(1)}%`,
    },
  ];

  constructor(private readonly prisma: PrismaService) {}

  async checkThresholds(deviceId: string, telemetry: IngestTelemetryDto) {
    const alerts: any[] = [];

    for (const threshold of this.thresholds) {
      if (threshold.check(telemetry)) {
        // Check if similar alert exists recently (within 1 hour)
        const recentAlert = await this.prisma.alert.findFirst({
          where: {
            deviceId,
            type: threshold.type,
            severity: threshold.severity,
            createdAt: {
              gte: new Date(Date.now() - 60 * 60 * 1000),
            },
          },
        });

        if (!recentAlert) {
          const alert = await this.prisma.alert.create({
            data: {
              deviceId,
              type: threshold.type,
              severity: threshold.severity,
              title: threshold.title,
              message: threshold.getMessage(telemetry),
              metadata: {
                telemetry: {
                  batteryLevel: telemetry.batteryLevel,
                  storageUsage: telemetry.storageUsage,
                  ramUsage: telemetry.ramUsage,
                  cpuUsage: telemetry.cpuUsage,
                },
              },
            },
          });

          alerts.push(alert);
          console.log(
            `Alert created for device ${deviceId}: ${threshold.title}`,
          );
        }
      }
    }

    return alerts;
  }

  async getAlerts(deviceId?: string, unreadOnly: boolean = false) {
    const where: any = {};

    if (deviceId) {
      where.deviceId = deviceId;
    }

    if (unreadOnly) {
      where.isRead = false;
    }

    return this.prisma.alert.findMany({
      where,
      include: {
        device: {
          select: { id: true, deviceId: true, name: true },
        },
      },
      orderBy: { createdAt: 'desc' },
      take: 100,
    });
  }

  async markAsRead(alertId: string) {
    return this.prisma.alert.update({
      where: { id: alertId },
      data: { isRead: true },
    });
  }

  async markAllAsRead(deviceId?: string) {
    return this.prisma.alert.updateMany({
      where: deviceId ? { deviceId, isRead: false } : { isRead: false },
      data: { isRead: true },
    });
  }
}
