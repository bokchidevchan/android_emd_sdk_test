import { Injectable, NotFoundException } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';
import { S3UploadService } from './s3/s3-upload.service';
import { FileType, FileDistributionStatus } from '@prisma/client';
import { JitterUtil } from '../common/utils/jitter.util';
import * as crypto from 'crypto';

export interface UploadedFile {
  filename: string;
  originalname: string;
  mimetype: string;
  size: number;
  buffer: Buffer;
}

@Injectable()
export class FilesService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly s3Service: S3UploadService,
  ) {}

  async uploadFile(file: UploadedFile, type: FileType) {
    // Calculate checksum
    const checksum = crypto
      .createHash('md5')
      .update(file.buffer)
      .digest('hex');

    // Upload to S3 (or local storage in dev)
    const { key, url } = await this.s3Service.upload(
      file.buffer,
      file.originalname,
      file.mimetype,
    );

    // Create file record
    return this.prisma.file.create({
      data: {
        filename: key || file.originalname,
        originalName: file.originalname,
        mimeType: file.mimetype,
        size: file.size,
        checksum,
        s3Key: key,
        cdnUrl: url,
        type,
      },
    });
  }

  async findAll(type?: FileType) {
    return this.prisma.file.findMany({
      where: type ? { type } : undefined,
      orderBy: { createdAt: 'desc' },
    });
  }

  async findOne(id: string) {
    const file = await this.prisma.file.findUnique({
      where: { id },
      include: {
        distributions: true,
      },
    });

    if (!file) {
      throw new NotFoundException(`File with ID ${id} not found`);
    }

    return file;
  }

  async delete(id: string) {
    const file = await this.findOne(id);

    // Delete from S3
    if (file.s3Key) {
      await this.s3Service.delete(file.s3Key);
    }

    // Delete from database
    return this.prisma.file.delete({
      where: { id },
    });
  }

  async getDownloadUrl(id: string) {
    const file = await this.findOne(id);

    if (file.cdnUrl) {
      // Generate signed URL if using CloudFront
      return {
        url: file.cdnUrl,
        expiresAt: new Date(Date.now() + 60 * 60 * 1000), // 1 hour
      };
    }

    if (file.s3Key) {
      return this.s3Service.getSignedUrl(file.s3Key, 3600);
    }

    throw new Error('File has no storage location');
  }

  async distributeFile(
    fileId: string,
    deviceIds: string[],
    windowMinutes?: number,
  ) {
    const file = await this.findOne(fileId);

    // Create distribution records with staggered scheduling
    const distributions = await Promise.all(
      deviceIds.map(async (deviceId, index) => {
        let scheduledAt: Date | undefined;

        if (windowMinutes && windowMinutes > 0) {
          const delay = JitterUtil.calculateSlotDelay(
            deviceIds.length,
            windowMinutes,
            index,
          );
          scheduledAt = new Date(Date.now() + delay);
        }

        return this.prisma.fileDistribution.create({
          data: {
            fileId,
            deviceId,
            status: FileDistributionStatus.PENDING,
            scheduledAt,
          },
        });
      }),
    );

    return {
      fileId,
      total: deviceIds.length,
      scheduled: distributions.filter((d) => d.scheduledAt).length,
      immediate: distributions.filter((d) => !d.scheduledAt).length,
      distributions: distributions.map((d) => ({
        id: d.id,
        deviceId: d.deviceId,
        scheduledAt: d.scheduledAt,
      })),
    };
  }

  async getDistributionStatus(fileId: string) {
    const distributions = await this.prisma.fileDistribution.findMany({
      where: { fileId },
    });

    const byStatus = {
      pending: distributions.filter(
        (d) => d.status === FileDistributionStatus.PENDING,
      ).length,
      inProgress: distributions.filter(
        (d) => d.status === FileDistributionStatus.IN_PROGRESS,
      ).length,
      completed: distributions.filter(
        (d) => d.status === FileDistributionStatus.COMPLETED,
      ).length,
      failed: distributions.filter(
        (d) => d.status === FileDistributionStatus.FAILED,
      ).length,
    };

    return {
      fileId,
      total: distributions.length,
      ...byStatus,
    };
  }

  async updateDistributionStatus(
    distributionId: string,
    status: FileDistributionStatus,
    error?: string,
  ) {
    const updateData: any = { status };

    if (status === FileDistributionStatus.IN_PROGRESS) {
      updateData.startedAt = new Date();
    } else if (
      status === FileDistributionStatus.COMPLETED ||
      status === FileDistributionStatus.FAILED
    ) {
      updateData.completedAt = new Date();
      if (error) {
        updateData.error = error;
      }
    }

    return this.prisma.fileDistribution.update({
      where: { id: distributionId },
      data: updateData,
    });
  }
}
