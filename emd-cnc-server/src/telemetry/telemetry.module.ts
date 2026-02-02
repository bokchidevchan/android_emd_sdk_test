import { Module } from '@nestjs/common';
import { TelemetryController } from './telemetry.controller';
import { TelemetryService } from './telemetry.service';
import { ThresholdAlertService } from './alerts/threshold-alert.service';

@Module({
  controllers: [TelemetryController],
  providers: [TelemetryService, ThresholdAlertService],
  exports: [TelemetryService, ThresholdAlertService],
})
export class TelemetryModule {}
