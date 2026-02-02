import {
  IsString,
  IsOptional,
  IsEnum,
  IsInt,
  IsBoolean,
  IsObject,
  IsArray,
  IsDateString,
  Min,
  Max,
} from 'class-validator';
import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import { CommandStatus, CommandType } from '@prisma/client';

export class CreateCommandDto {
  @ApiProperty({ description: 'Target device ID' })
  @IsString()
  deviceId: string;

  @ApiProperty({ enum: CommandType })
  @IsEnum(CommandType)
  type: CommandType;

  @ApiPropertyOptional({ description: 'Command payload as JSON' })
  @IsObject()
  @IsOptional()
  payload?: Record<string, any>;

  @ApiPropertyOptional({ description: 'Priority (higher = more important)', default: 0 })
  @IsInt()
  @Min(0)
  @Max(100)
  @IsOptional()
  priority?: number;

  @ApiPropertyOptional({ description: 'Schedule command for later execution' })
  @IsDateString()
  @IsOptional()
  scheduledAt?: string;

  @ApiPropertyOptional({ description: 'Maximum retry attempts', default: 3 })
  @IsInt()
  @Min(0)
  @Max(10)
  @IsOptional()
  maxRetries?: number;
}

export class BatchCommandDto {
  @ApiProperty({ description: 'Target device IDs' })
  @IsArray()
  @IsString({ each: true })
  deviceIds: string[];

  @ApiProperty({ enum: CommandType })
  @IsEnum(CommandType)
  type: CommandType;

  @ApiPropertyOptional({ description: 'Command payload as JSON' })
  @IsObject()
  @IsOptional()
  payload?: Record<string, any>;

  @ApiPropertyOptional({ description: 'Priority', default: 0 })
  @IsInt()
  @Min(0)
  @Max(100)
  @IsOptional()
  priority?: number;

  @ApiPropertyOptional({ description: 'Time window in minutes for staggered delivery' })
  @IsInt()
  @Min(0)
  @Max(60)
  @IsOptional()
  windowMinutes?: number;
}

export class UpdateCommandResultDto {
  @ApiProperty()
  @IsBoolean()
  success: boolean;

  @ApiPropertyOptional()
  @IsObject()
  @IsOptional()
  result?: Record<string, any>;

  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  errorMessage?: string;
}

export class CommandQueryDto {
  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  deviceId?: string;

  @ApiPropertyOptional({ enum: CommandStatus })
  @IsEnum(CommandStatus)
  @IsOptional()
  status?: CommandStatus;

  @ApiPropertyOptional({ enum: CommandType })
  @IsEnum(CommandType)
  @IsOptional()
  type?: CommandType;

  @ApiPropertyOptional({ default: 1 })
  @Transform(({ value }) => parseInt(value, 10))
  @IsInt()
  @Min(1)
  @IsOptional()
  page?: number = 1;

  @ApiPropertyOptional({ default: 20 })
  @Transform(({ value }) => parseInt(value, 10))
  @IsInt()
  @Min(1)
  @Max(100)
  @IsOptional()
  limit?: number = 20;
}
