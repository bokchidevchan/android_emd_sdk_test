import { Module, forwardRef } from '@nestjs/common';
import { CommandsController } from './commands.controller';
import { CommandsService } from './commands.service';
import { CommandDispatcherService } from './dispatcher/command-dispatcher.service';
import { BatchDispatcherService } from './dispatcher/batch-dispatcher.service';
import { MqttModule } from '../mqtt/mqtt.module';
import { FcmModule } from '../fcm/fcm.module';
import { DevicesModule } from '../devices/devices.module';

@Module({
  imports: [
    forwardRef(() => MqttModule),
    FcmModule,
    DevicesModule,
  ],
  controllers: [CommandsController],
  providers: [CommandsService, CommandDispatcherService, BatchDispatcherService],
  exports: [CommandsService, CommandDispatcherService],
})
export class CommandsModule {}
