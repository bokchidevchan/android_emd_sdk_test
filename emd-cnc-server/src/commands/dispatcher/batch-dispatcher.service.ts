import { Injectable } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { CommandDispatcherService, CommandWithDevice } from './command-dispatcher.service';
import { JitterUtil } from '../../common/utils/jitter.util';
import { BatchCommandDto } from '../dto/command.dto';
import { CommandType } from '@prisma/client';

@Injectable()
export class BatchDispatcherService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly dispatcherService: CommandDispatcherService,
  ) {}

  /**
   * Dispatch commands to multiple devices with optional time windowing.
   */
  async dispatchBatch(dto: BatchCommandDto, userId: string) {
    const { deviceIds, type, payload, priority, windowMinutes } = dto;

    // Create all commands
    const commands = await Promise.all(
      deviceIds.map(async (deviceId, index) => {
        // Calculate scheduled time with jitter for thundering herd prevention
        let scheduledAt: Date | undefined;

        if (windowMinutes && windowMinutes > 0) {
          const delay = JitterUtil.calculateSlotDelay(
            deviceIds.length,
            windowMinutes,
            index,
          );
          scheduledAt = new Date(Date.now() + delay);
        }

        return this.prisma.command.create({
          data: {
            type: type as CommandType,
            payload: payload as any,
            priority: priority || 0,
            scheduledAt,
            deviceId,
            userId,
          },
          include: { device: true },
        });
      }),
    );

    // Dispatch commands that are not scheduled
    const immediateCommands = commands.filter((cmd) => !cmd.scheduledAt);
    const scheduledCommands = commands.filter((cmd) => cmd.scheduledAt);

    const results = {
      total: commands.length,
      immediate: immediateCommands.length,
      scheduled: scheduledCommands.length,
      dispatched: 0,
      failed: 0,
    };

    // Dispatch immediate commands
    for (const command of immediateCommands) {
      try {
        const success = await this.dispatcherService.dispatch(
          command as CommandWithDevice,
        );
        if (success) {
          results.dispatched++;
        } else {
          results.failed++;
        }
      } catch (error) {
        console.error(`Failed to dispatch command ${command.id}:`, error);
        results.failed++;
      }
    }

    return {
      ...results,
      commands: commands.map((cmd) => ({
        id: cmd.id,
        deviceId: cmd.deviceId,
        status: cmd.status,
        scheduledAt: cmd.scheduledAt,
      })),
    };
  }

  /**
   * Dispatch scheduled commands that are due.
   */
  async processScheduledCommands(): Promise<number> {
    const commands = await this.prisma.command.findMany({
      where: {
        status: 'PENDING',
        scheduledAt: { lte: new Date() },
      },
      include: { device: true },
      take: 100,
      orderBy: { scheduledAt: 'asc' },
    });

    let dispatched = 0;

    for (const command of commands) {
      try {
        const success = await this.dispatcherService.dispatch(
          command as CommandWithDevice,
        );
        if (success) {
          dispatched++;
        }
      } catch (error) {
        console.error(`Failed to dispatch scheduled command ${command.id}:`, error);
      }
    }

    return dispatched;
  }
}
