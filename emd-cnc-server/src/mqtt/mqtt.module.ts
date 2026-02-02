import { Module, forwardRef } from '@nestjs/common';
import { MqttService } from './mqtt.service';
import { LwtHandler } from './handlers/lwt.handler';
import { DevicesModule } from '../devices/devices.module';

@Module({
  imports: [DevicesModule],
  providers: [MqttService, LwtHandler],
  exports: [MqttService],
})
export class MqttModule {}
