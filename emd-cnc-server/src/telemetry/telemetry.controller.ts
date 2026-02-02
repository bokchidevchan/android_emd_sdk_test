import {
  Controller,
  Get,
  Post,
  Body,
  Param,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiTags, ApiOperation, ApiBearerAuth } from '@nestjs/swagger';
import { TelemetryService } from './telemetry.service';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { Public } from '../auth/decorators/public.decorator';
import { IngestTelemetryDto, TelemetryQueryDto } from './dto/telemetry.dto';

@ApiTags('telemetry')
@Controller('telemetry')
export class TelemetryController {
  constructor(private readonly telemetryService: TelemetryService) {}

  @Post()
  @Public()
  @ApiOperation({ summary: 'Ingest telemetry data from device' })
  async ingest(@Body() dto: IngestTelemetryDto) {
    return this.telemetryService.ingest(dto);
  }

  @Get('device/:deviceId')
  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @ApiOperation({ summary: 'Get telemetry history for a device' })
  async getDeviceTelemetry(
    @Param('deviceId') deviceId: string,
    @Query() query: TelemetryQueryDto,
  ) {
    return this.telemetryService.getDeviceTelemetry(deviceId, query);
  }

  @Get('device/:deviceId/latest')
  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @ApiOperation({ summary: 'Get latest telemetry for a device' })
  async getLatestTelemetry(@Param('deviceId') deviceId: string) {
    return this.telemetryService.getLatestTelemetry(deviceId);
  }

  @Get('device/:deviceId/aggregated')
  @ApiBearerAuth()
  @UseGuards(JwtAuthGuard)
  @ApiOperation({ summary: 'Get aggregated metrics for a device' })
  async getAggregatedMetrics(
    @Param('deviceId') deviceId: string,
    @Query('hours') hours?: number,
  ) {
    return this.telemetryService.getAggregatedMetrics(deviceId, hours);
  }
}
