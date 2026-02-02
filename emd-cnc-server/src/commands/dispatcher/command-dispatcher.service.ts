import { Injectable, Inject, forwardRef } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { MqttService } from '../../mqtt/mqtt.service';
import { FcmService } from '../../fcm/fcm.service';
import { CommandStatus, Command, Device } from '@prisma/client';

export interface CommandWithDevice extends Command {
  device: Device;
}

@Injectable()
export class CommandDispatcherService {
  constructor(
    private readonly prisma: PrismaService,
    @Inject(forwardRef(() => MqttService))
    private readonly mqttService: MqttService,
    private readonly fcmService: FcmService,
  ) {}

  /**
   * Dispatch a command to a device using MQTT with FCM fallback.
   */
  async dispatch(command: CommandWithDevice): Promise<boolean> {
    const { device } = command;

    // Update status to QUEUED
    await this.prisma.command.update({
      where: { id: command.id },
      data: { status: CommandStatus.QUEUED },
    });

    // Try MQTT first (real-time)
    const mqttSent = await this.sendViaMqtt(command);

    if (mqttSent) {
      await this.prisma.command.update({
        where: { id: command.id },
        data: {
          status: CommandStatus.SENT,
          sentAt: new Date(),
        },
      });
      return true;
    }

    // Fallback to FCM if MQTT fails and device has FCM token
    if (device.fcmToken) {
      const fcmSent = await this.sendViaFcm(command);

      if (fcmSent) {
        await this.prisma.command.update({
          where: { id: command.id },
          data: {
            status: CommandStatus.SENT,
            sentAt: new Date(),
          },
        });
        return true;
      }
    }

    // Mark as pending for retry
    console.log(`Failed to dispatch command ${command.id}, will retry later`);
    return false;
  }

  private async sendViaMqtt(command: CommandWithDevice): Promise<boolean> {
    try {
      const topic = `edm/devices/${command.device.deviceId}/command`;
      const message = {
        commandId: command.id,
        type: command.type,
        payload: command.payload,
        priority: command.priority,
        timestamp: new Date().toISOString(),
      };

      await this.mqttService.publish(topic, JSON.stringify(message));
      console.log(`Command ${command.id} sent via MQTT to ${command.device.deviceId}`);
      return true;
    } catch (error) {
      console.error(`MQTT dispatch failed for command ${command.id}:`, error);
      return false;
    }
  }

  private async sendViaFcm(command: CommandWithDevice): Promise<boolean> {
    if (!command.device.fcmToken) {
      return false;
    }

    try {
      const message = {
        commandId: command.id,
        type: command.type,
        payload: JSON.stringify(command.payload || {}),
      };

      const success = await this.fcmService.sendToDevice(
        command.device.fcmToken,
        {
          data: message,
          notification: undefined, // Data-only message
        },
      );

      if (success) {
        console.log(`Command ${command.id} sent via FCM to ${command.device.deviceId}`);
      }

      return success;
    } catch (error) {
      console.error(`FCM dispatch failed for command ${command.id}:`, error);
      return false;
    }
  }

  /**
   * Retry failed commands.
   */
  async retryFailedCommands(): Promise<number> {
    const commands = await this.prisma.command.findMany({
      where: {
        status: { in: [CommandStatus.PENDING, CommandStatus.QUEUED] },
        retryCount: { lt: 3 },
        OR: [{ scheduledAt: null }, { scheduledAt: { lte: new Date() } }],
      },
      include: { device: true },
      take: 100,
      orderBy: [{ priority: 'desc' }, { createdAt: 'asc' }],
    });

    let successCount = 0;

    for (const command of commands) {
      const success = await this.dispatch(command);
      if (success) {
        successCount++;
      } else {
        await this.prisma.command.update({
          where: { id: command.id },
          data: { retryCount: { increment: 1 } },
        });
      }
    }

    return successCount;
  }
}
