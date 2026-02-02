import {
  Controller,
  Get,
  Post,
  Put,
  Delete,
  Body,
  Param,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiTags, ApiOperation, ApiBearerAuth, ApiResponse } from '@nestjs/swagger';
import { DevicesService } from './devices.service';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CreateDeviceDto, UpdateDeviceDto, DeviceQueryDto } from './dto/device.dto';

@ApiTags('devices')
@ApiBearerAuth()
@UseGuards(JwtAuthGuard)
@Controller('devices')
export class DevicesController {
  constructor(private readonly devicesService: DevicesService) {}

  @Get()
  @ApiOperation({ summary: 'Get all devices with pagination' })
  async findAll(@Query() query: DeviceQueryDto) {
    return this.devicesService.findAll(query);
  }

  @Get('stats')
  @ApiOperation({ summary: 'Get device statistics' })
  async getStats() {
    return this.devicesService.getDeviceStats();
  }

  @Get(':id')
  @ApiOperation({ summary: 'Get device by ID' })
  @ApiResponse({ status: 404, description: 'Device not found' })
  async findOne(@Param('id') id: string) {
    return this.devicesService.findOne(id);
  }

  @Post()
  @ApiOperation({ summary: 'Create a new device' })
  async create(@Body() dto: CreateDeviceDto) {
    return this.devicesService.create(dto);
  }

  @Put(':id')
  @ApiOperation({ summary: 'Update device' })
  async update(@Param('id') id: string, @Body() dto: UpdateDeviceDto) {
    return this.devicesService.update(id, dto);
  }

  @Delete(':id')
  @ApiOperation({ summary: 'Delete device' })
  async delete(@Param('id') id: string) {
    return this.devicesService.delete(id);
  }

  @Put(':id/group/:groupId')
  @ApiOperation({ summary: 'Assign device to group' })
  async assignToGroup(
    @Param('id') id: string,
    @Param('groupId') groupId: string,
  ) {
    return this.devicesService.assignToGroup(id, groupId);
  }

  @Put(':id/policy/:policyId')
  @ApiOperation({ summary: 'Assign policy to device' })
  async assignPolicy(
    @Param('id') id: string,
    @Param('policyId') policyId: string,
  ) {
    return this.devicesService.assignPolicy(id, policyId);
  }
}
