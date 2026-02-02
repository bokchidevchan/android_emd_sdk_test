import { Module } from '@nestjs/common';
import { DevicesController } from './devices.controller';
import { DevicesService } from './devices.service';
import { ProvisioningController } from './provisioning/provisioning.controller';
import { ProvisioningService } from './provisioning/provisioning.service';

@Module({
  controllers: [DevicesController, ProvisioningController],
  providers: [DevicesService, ProvisioningService],
  exports: [DevicesService],
})
export class DevicesModule {}
