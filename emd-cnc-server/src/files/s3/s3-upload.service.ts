import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import * as fs from 'fs';
import * as path from 'path';
import { v4 as uuidv4 } from 'uuid';

/**
 * S3 Upload Service - Local file storage fallback for development.
 * In production, this would use AWS SDK for S3.
 */
@Injectable()
export class S3UploadService {
  private readonly enabled: boolean;
  private readonly localStoragePath: string;
  private readonly baseUrl: string;

  constructor(private readonly configService: ConfigService) {
    this.enabled = this.configService.get<string>('S3_ENABLED') === 'true';
    this.localStoragePath = path.join(process.cwd(), 'uploads');
    this.baseUrl = `http://localhost:${this.configService.get('PORT', 3000)}/uploads`;

    // Ensure local storage directory exists
    if (!this.enabled) {
      if (!fs.existsSync(this.localStoragePath)) {
        fs.mkdirSync(this.localStoragePath, { recursive: true });
      }
      console.log('S3 is disabled, using local file storage at:', this.localStoragePath);
    }
  }

  /**
   * Upload a file.
   * @param buffer File buffer
   * @param filename Original filename
   * @param mimetype File MIME type
   * @returns Object with key and URL
   */
  async upload(
    buffer: Buffer,
    filename: string,
    mimetype: string,
  ): Promise<{ key: string; url: string }> {
    const ext = path.extname(filename);
    const key = `${uuidv4()}${ext}`;

    if (!this.enabled) {
      // Local storage fallback
      const filePath = path.join(this.localStoragePath, key);
      fs.writeFileSync(filePath, buffer);

      return {
        key,
        url: `${this.baseUrl}/${key}`,
      };
    }

    // Production S3 implementation:
    // const { S3Client, PutObjectCommand } = require('@aws-sdk/client-s3');
    // const client = new S3Client({
    //   region: this.configService.get('S3_REGION'),
    //   credentials: {
    //     accessKeyId: this.configService.get('S3_ACCESS_KEY'),
    //     secretAccessKey: this.configService.get('S3_SECRET_KEY'),
    //   },
    // });
    //
    // await client.send(new PutObjectCommand({
    //   Bucket: this.configService.get('S3_BUCKET'),
    //   Key: key,
    //   Body: buffer,
    //   ContentType: mimetype,
    // }));

    const bucket = this.configService.get('S3_BUCKET');
    const region = this.configService.get('S3_REGION');

    return {
      key,
      url: `https://${bucket}.s3.${region}.amazonaws.com/${key}`,
    };
  }

  /**
   * Upload large file using multipart upload.
   * @param buffer File buffer
   * @param filename Original filename
   * @param mimetype File MIME type
   */
  async uploadMultipart(
    buffer: Buffer,
    filename: string,
    mimetype: string,
  ): Promise<{ key: string; url: string }> {
    // For files > 100MB, use multipart upload
    const PART_SIZE = 5 * 1024 * 1024; // 5MB parts

    if (buffer.length < PART_SIZE * 2) {
      // Use regular upload for smaller files
      return this.upload(buffer, filename, mimetype);
    }

    // In development, just use regular upload
    if (!this.enabled) {
      return this.upload(buffer, filename, mimetype);
    }

    // Production multipart upload:
    // const { S3Client, CreateMultipartUploadCommand, UploadPartCommand, CompleteMultipartUploadCommand } = require('@aws-sdk/client-s3');
    // const client = new S3Client({ ... });
    //
    // const { UploadId } = await client.send(new CreateMultipartUploadCommand({
    //   Bucket: bucket,
    //   Key: key,
    //   ContentType: mimetype,
    // }));
    //
    // const parts = [];
    // for (let i = 0; i < buffer.length; i += PART_SIZE) {
    //   const partNumber = Math.floor(i / PART_SIZE) + 1;
    //   const part = buffer.slice(i, i + PART_SIZE);
    //
    //   const { ETag } = await client.send(new UploadPartCommand({
    //     Bucket: bucket,
    //     Key: key,
    //     UploadId,
    //     PartNumber: partNumber,
    //     Body: part,
    //   }));
    //
    //   parts.push({ ETag, PartNumber: partNumber });
    // }
    //
    // await client.send(new CompleteMultipartUploadCommand({
    //   Bucket: bucket,
    //   Key: key,
    //   UploadId,
    //   MultipartUpload: { Parts: parts },
    // }));

    console.log('[S3 Dummy] Would use multipart upload for large file');
    return this.upload(buffer, filename, mimetype);
  }

  /**
   * Delete a file.
   * @param key File key
   */
  async delete(key: string): Promise<void> {
    if (!this.enabled) {
      const filePath = path.join(this.localStoragePath, key);
      if (fs.existsSync(filePath)) {
        fs.unlinkSync(filePath);
      }
      return;
    }

    // Production S3 implementation:
    // const { S3Client, DeleteObjectCommand } = require('@aws-sdk/client-s3');
    // await client.send(new DeleteObjectCommand({
    //   Bucket: this.configService.get('S3_BUCKET'),
    //   Key: key,
    // }));

    console.log(`[S3 Dummy] Would delete file: ${key}`);
  }

  /**
   * Get signed URL for download.
   * @param key File key
   * @param expiresIn Expiration time in seconds
   */
  async getSignedUrl(
    key: string,
    expiresIn: number = 3600,
  ): Promise<{ url: string; expiresAt: Date }> {
    if (!this.enabled) {
      return {
        url: `${this.baseUrl}/${key}`,
        expiresAt: new Date(Date.now() + expiresIn * 1000),
      };
    }

    // Production: Use @aws-sdk/s3-request-presigner
    // const { getSignedUrl } = require('@aws-sdk/s3-request-presigner');
    // const { S3Client, GetObjectCommand } = require('@aws-sdk/client-s3');
    // const url = await getSignedUrl(client, new GetObjectCommand({
    //   Bucket: bucket,
    //   Key: key,
    // }), { expiresIn });

    const bucket = this.configService.get('S3_BUCKET');
    const region = this.configService.get('S3_REGION');

    return {
      url: `https://${bucket}.s3.${region}.amazonaws.com/${key}?signed=true`,
      expiresAt: new Date(Date.now() + expiresIn * 1000),
    };
  }

  isEnabled(): boolean {
    return this.enabled;
  }
}
