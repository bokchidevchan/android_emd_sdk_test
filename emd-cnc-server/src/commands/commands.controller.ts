import {
  Controller,
  Get,
  Post,
  Put,
  Body,
  Param,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiTags, ApiOperation, ApiBearerAuth } from '@nestjs/swagger';
import { CommandsService } from './commands.service';
import { CommandDispatcherService } from './dispatcher/command-dispatcher.service';
import { BatchDispatcherService } from './dispatcher/batch-dispatcher.service';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import {
  CreateCommandDto,
  BatchCommandDto,
  UpdateCommandResultDto,
  CommandQueryDto,
} from './dto/command.dto';

@ApiTags('commands')
@ApiBearerAuth()
@UseGuards(JwtAuthGuard)
@Controller('commands')
export class CommandsController {
  constructor(
    private readonly commandsService: CommandsService,
    private readonly dispatcherService: CommandDispatcherService,
    private readonly batchDispatcherService: BatchDispatcherService,
  ) {}

  @Get()
  @ApiOperation({ summary: 'Get all commands with pagination' })
  async findAll(@Query() query: CommandQueryDto) {
    return this.commandsService.findAll(query);
  }

  @Get('stats')
  @ApiOperation({ summary: 'Get command statistics' })
  async getStats() {
    return this.commandsService.getCommandStats();
  }

  @Get(':id')
  @ApiOperation({ summary: 'Get command by ID' })
  async findOne(@Param('id') id: string) {
    return this.commandsService.findOne(id);
  }

  @Post()
  @ApiOperation({ summary: 'Create and dispatch a command to a device' })
  async create(
    @Body() dto: CreateCommandDto,
    @CurrentUser('id') userId: string,
  ) {
    const command = await this.commandsService.create(dto, userId);
    await this.dispatcherService.dispatch(command);
    return command;
  }

  @Post('batch')
  @ApiOperation({ summary: 'Create and dispatch commands to multiple devices' })
  async createBatch(
    @Body() dto: BatchCommandDto,
    @CurrentUser('id') userId: string,
  ) {
    return this.batchDispatcherService.dispatchBatch(dto, userId);
  }

  @Put(':id/result')
  @ApiOperation({ summary: 'Update command result (from device)' })
  async updateResult(
    @Param('id') id: string,
    @Body() dto: UpdateCommandResultDto,
  ) {
    return this.commandsService.updateResult(id, dto);
  }

  @Post(':id/cancel')
  @ApiOperation({ summary: 'Cancel a pending command' })
  async cancel(@Param('id') id: string) {
    return this.commandsService.cancel(id);
  }
}
