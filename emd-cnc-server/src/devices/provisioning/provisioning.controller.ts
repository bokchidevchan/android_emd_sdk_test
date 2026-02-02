import { Controller, Post, Param, Body, UseGuards } from '@nestjs/common';
import { ApiTags, ApiOperation, ApiBearerAuth } from '@nestjs/swagger';
import { ProvisioningService } from './provisioning.service';
import { ProvisionDeviceDto } from './dto/provisioning.dto';
import { Public } from '../../auth/decorators/public.decorator';

@ApiTags('devices')
@Controller('devices')
export class ProvisioningController {
  constructor(private readonly provisioningService: ProvisioningService) {}

  @Post('provision')
  @Public()
  @ApiOperation({ summary: 'Provision/enroll a device' })
  async provisionDevice(@Body() dto: ProvisionDeviceDto) {
    return this.provisioningService.provisionDevice(dto);
  }

  @Post(':id/activate')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Activate a pending device' })
  async activateDevice(@Param('id') id: string) {
    return this.provisioningService.activateDevice(id);
  }

  @Post(':id/suspend')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Suspend a device' })
  async suspendDevice(@Param('id') id: string) {
    return this.provisioningService.suspendDevice(id);
  }

  @Post(':id/decommission')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Decommission a device' })
  async decommissionDevice(@Param('id') id: string) {
    return this.provisioningService.decommissionDevice(id);
  }
}
