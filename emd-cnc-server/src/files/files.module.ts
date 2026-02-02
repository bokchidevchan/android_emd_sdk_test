import { Module } from '@nestjs/common';
import { FilesController } from './files.controller';
import { FilesService } from './files.service';
import { S3UploadService } from './s3/s3-upload.service';

@Module({
  controllers: [FilesController],
  providers: [FilesService, S3UploadService],
  exports: [FilesService],
})
export class FilesModule {}
