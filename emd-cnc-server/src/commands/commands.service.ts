import { Injectable, NotFoundException } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';
import { CommandStatus, CommandType } from '@prisma/client';
import { CreateCommandDto, UpdateCommandResultDto, CommandQueryDto } from './dto/command.dto';

@Injectable()
export class CommandsService {
  constructor(private readonly prisma: PrismaService) {}

  async create(dto: CreateCommandDto, userId?: string) {
    return this.prisma.command.create({
      data: {
        type: dto.type as CommandType,
        payload: dto.payload,
        priority: dto.priority || 0,
        scheduledAt: dto.scheduledAt,
        deviceId: dto.deviceId,
        userId,
        maxRetries: dto.maxRetries || 3,
      },
      include: {
        device: true,
      },
    });
  }

  async createBatch(dto: CreateCommandDto, deviceIds: string[], userId?: string) {
    return this.prisma.command.createMany({
      data: deviceIds.map((deviceId) => ({
        type: dto.type as CommandType,
        payload: dto.payload,
        priority: dto.priority || 0,
        scheduledAt: dto.scheduledAt,
        deviceId,
        userId,
        maxRetries: dto.maxRetries || 3,
      })),
    });
  }

  async findAll(query: CommandQueryDto) {
    const { deviceId, status, type, page = 1, limit = 20 } = query;

    const where: any = {};

    if (deviceId) {
      where.deviceId = deviceId;
    }

    if (status) {
      where.status = status;
    }

    if (type) {
      where.type = type;
    }

    const [commands, total] = await Promise.all([
      this.prisma.command.findMany({
        where,
        include: {
          device: {
            select: { id: true, deviceId: true, name: true },
          },
          user: {
            select: { id: true, name: true, email: true },
          },
        },
        skip: (page - 1) * limit,
        take: limit,
        orderBy: { createdAt: 'desc' },
      }),
      this.prisma.command.count({ where }),
    ]);

    return {
      data: commands,
      meta: {
        total,
        page,
        limit,
        totalPages: Math.ceil(total / limit),
      },
    };
  }

  async findOne(id: string) {
    const command = await this.prisma.command.findUnique({
      where: { id },
      include: {
        device: true,
        user: true,
      },
    });

    if (!command) {
      throw new NotFoundException(`Command with ID ${id} not found`);
    }

    return command;
  }

  async updateStatus(id: string, status: CommandStatus) {
    const updateData: any = { status };

    if (status === CommandStatus.SENT) {
      updateData.sentAt = new Date();
    } else if (status === CommandStatus.DELIVERED) {
      updateData.deliveredAt = new Date();
    } else if (
      status === CommandStatus.COMPLETED ||
      status === CommandStatus.FAILED
    ) {
      updateData.completedAt = new Date();
    }

    return this.prisma.command.update({
      where: { id },
      data: updateData,
    });
  }

  async updateResult(id: string, dto: UpdateCommandResultDto) {
    return this.prisma.command.update({
      where: { id },
      data: {
        status: dto.success ? CommandStatus.COMPLETED : CommandStatus.FAILED,
        result: dto.result,
        errorMessage: dto.errorMessage,
        completedAt: new Date(),
      },
    });
  }

  async incrementRetry(id: string) {
    return this.prisma.command.update({
      where: { id },
      data: {
        retryCount: { increment: 1 },
      },
    });
  }

  async cancel(id: string) {
    const command = await this.findOne(id);

    if (
      command.status === CommandStatus.COMPLETED ||
      command.status === CommandStatus.FAILED
    ) {
      throw new Error('Cannot cancel completed or failed command');
    }

    return this.prisma.command.update({
      where: { id },
      data: { status: CommandStatus.CANCELLED },
    });
  }

  async getPendingCommands(deviceId: string) {
    return this.prisma.command.findMany({
      where: {
        deviceId,
        status: { in: [CommandStatus.PENDING, CommandStatus.QUEUED] },
        OR: [
          { scheduledAt: null },
          { scheduledAt: { lte: new Date() } },
        ],
      },
      orderBy: [{ priority: 'desc' }, { createdAt: 'asc' }],
    });
  }

  async getCommandStats() {
    const [total, pending, completed, failed] = await Promise.all([
      this.prisma.command.count(),
      this.prisma.command.count({ where: { status: CommandStatus.PENDING } }),
      this.prisma.command.count({ where: { status: CommandStatus.COMPLETED } }),
      this.prisma.command.count({ where: { status: CommandStatus.FAILED } }),
    ]);

    return { total, pending, completed, failed };
  }
}
