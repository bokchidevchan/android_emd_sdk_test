import { Injectable } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { DevicesService } from '../../devices/devices.service';
import { AlertSeverity, AlertType } from '@prisma/client';

/**
 * Handler for MQTT Last Will Testament (LWT) messages.
 * LWT is used to detect unexpected device disconnections.
 */
@Injectable()
export class LwtHandler {
  constructor(
    private readonly prisma: PrismaService,
    private readonly devicesService: DevicesService,
  ) {}

  /**
   * Handle LWT message when a device disconnects unexpectedly.
   */
  async handleLwt(deviceId: string, message: string) {
    console.log(`LWT received for device ${deviceId}: ${message}`);

    try {
      // Mark device as offline
      await this.devicesService.setDeviceOffline(deviceId);

      // Create an alert
      const device = await this.devicesService.findByDeviceId(deviceId);

      if (device) {
        await this.prisma.alert.create({
          data: {
            deviceId: device.id,
            type: AlertType.DEVICE_OFFLINE,
            severity: AlertSeverity.WARNING,
            title: 'Device Offline',
            message: `Device ${device.name || deviceId} disconnected unexpectedly`,
            metadata: {
              lwtMessage: message,
              lastSeenAt: device.lastSeenAt?.toISOString(),
            },
          },
        });

        console.log(`Alert created for device offline: ${deviceId}`);
      }
    } catch (error) {
      console.error(`Error handling LWT for device ${deviceId}:`, error);
    }
  }

  /**
   * Get the LWT topic for a device.
   */
  static getLwtTopic(deviceId: string): string {
    return `edm/devices/${deviceId}/lwt`;
  }

  /**
   * Get the LWT message for a device.
   */
  static getLwtMessage(): string {
    return JSON.stringify({
      status: 'offline',
      reason: 'unexpected_disconnect',
      timestamp: new Date().toISOString(),
    });
  }
}
