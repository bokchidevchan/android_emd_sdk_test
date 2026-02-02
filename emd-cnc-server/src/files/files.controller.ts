import {
  Controller,
  Get,
  Post,
  Delete,
  Param,
  Body,
  Query,
  UseGuards,
  UseInterceptors,
  UploadedFile,
} from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import { ApiTags, ApiOperation, ApiBearerAuth, ApiConsumes, ApiBody } from '@nestjs/swagger';
import { FilesService, UploadedFile as IUploadedFile } from './files.service';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { FileType } from '@prisma/client';

class DistributeFileDto {
  deviceIds: string[];
  windowMinutes?: number;
}

@ApiTags('files')
@ApiBearerAuth()
@UseGuards(JwtAuthGuard)
@Controller('files')
export class FilesController {
  constructor(private readonly filesService: FilesService) {}

  @Get()
  @ApiOperation({ summary: 'Get all files' })
  async findAll(@Query('type') type?: FileType) {
    return this.filesService.findAll(type);
  }

  @Get(':id')
  @ApiOperation({ summary: 'Get file by ID' })
  async findOne(@Param('id') id: string) {
    return this.filesService.findOne(id);
  }

  @Get(':id/download-url')
  @ApiOperation({ summary: 'Get signed download URL for file' })
  async getDownloadUrl(@Param('id') id: string) {
    return this.filesService.getDownloadUrl(id);
  }

  @Post('upload')
  @ApiOperation({ summary: 'Upload a file' })
  @ApiConsumes('multipart/form-data')
  @ApiBody({
    schema: {
      type: 'object',
      properties: {
        file: { type: 'string', format: 'binary' },
        type: { type: 'string', enum: Object.values(FileType) },
      },
    },
  })
  @UseInterceptors(FileInterceptor('file'))
  async upload(
    @UploadedFile() file: Express.Multer.File,
    @Body('type') type: FileType = FileType.OTHER,
  ) {
    const uploadedFile: IUploadedFile = {
      filename: file.filename || file.originalname,
      originalname: file.originalname,
      mimetype: file.mimetype,
      size: file.size,
      buffer: file.buffer,
    };

    return this.filesService.uploadFile(uploadedFile, type);
  }

  @Delete(':id')
  @ApiOperation({ summary: 'Delete a file' })
  async delete(@Param('id') id: string) {
    return this.filesService.delete(id);
  }

  @Post(':id/distribute')
  @ApiOperation({ summary: 'Distribute file to devices' })
  async distribute(
    @Param('id') id: string,
    @Body() dto: DistributeFileDto,
  ) {
    return this.filesService.distributeFile(
      id,
      dto.deviceIds,
      dto.windowMinutes,
    );
  }

  @Get(':id/distribution-status')
  @ApiOperation({ summary: 'Get file distribution status' })
  async getDistributionStatus(@Param('id') id: string) {
    return this.filesService.getDistributionStatus(id);
  }
}
