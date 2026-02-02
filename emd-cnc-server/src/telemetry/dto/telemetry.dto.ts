import {
  IsString,
  IsOptional,
  IsNumber,
  IsBoolean,
  IsInt,
  IsDateString,
  Min,
  Max,
} from 'class-validator';
import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform } from 'class-transformer';

export class IngestTelemetryDto {
  @ApiProperty({ description: 'Android device ID' })
  @IsString()
  deviceId: string;

  @ApiPropertyOptional()
  @IsNumber()
  @Min(0)
  @Max(100)
  @IsOptional()
  cpuUsage?: number;

  @ApiPropertyOptional()
  @IsNumber()
  @Min(0)
  @Max(100)
  @IsOptional()
  ramUsage?: number;

  @ApiPropertyOptional()
  @IsNumber()
  @Min(0)
  @Max(100)
  @IsOptional()
  storageUsage?: number;

  @ApiPropertyOptional()
  @IsInt()
  @Min(0)
  @Max(100)
  @IsOptional()
  batteryLevel?: number;

  @ApiPropertyOptional()
  @IsBoolean()
  @IsOptional()
  isCharging?: boolean;

  @ApiPropertyOptional()
  @IsNumber()
  @IsOptional()
  batteryTemperature?: number;

  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  networkType?: string;

  @ApiPropertyOptional()
  @IsInt()
  @Min(0)
  @Max(4)
  @IsOptional()
  signalStrength?: number;

  @ApiPropertyOptional()
  @IsBoolean()
  @IsOptional()
  wifiEnabled?: boolean;

  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  wifiSsid?: string;

  @ApiPropertyOptional()
  @IsBoolean()
  @IsOptional()
  isScreenOn?: boolean;

  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  appVersion?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  timestamp?: string;
}

export class TelemetryQueryDto {
  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  startDate?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  endDate?: string;

  @ApiPropertyOptional({ default: 100 })
  @Transform(({ value }) => parseInt(value, 10))
  @IsInt()
  @Min(1)
  @Max(1000)
  @IsOptional()
  limit?: number = 100;
}
