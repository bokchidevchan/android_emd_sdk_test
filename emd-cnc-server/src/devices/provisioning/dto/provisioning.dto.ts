import { IsString, IsOptional, IsInt, IsBoolean } from 'class-validator';
import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';

export class ProvisionDeviceDto {
  @ApiProperty({ description: 'Android device ID' })
  @IsString()
  deviceId: string;

  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  model?: string;

  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  manufacturer?: string;

  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  osVersion?: string;

  @ApiPropertyOptional()
  @IsInt()
  @IsOptional()
  sdkVersion?: number;

  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  serialNumber?: string;

  @ApiPropertyOptional({ description: 'Is device running as Device Owner' })
  @IsBoolean()
  @IsOptional()
  isDeviceOwner?: boolean;

  @ApiPropertyOptional({ description: 'FCM registration token' })
  @IsString()
  @IsOptional()
  fcmToken?: string;
}
