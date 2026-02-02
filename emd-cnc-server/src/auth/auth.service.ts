import {
  Injectable,
  UnauthorizedException,
  ConflictException,
} from '@nestjs/common';
import { JwtService } from '@nestjs/jwt';
import { ConfigService } from '@nestjs/config';
import * as bcrypt from 'bcrypt';
import { PrismaService } from '../prisma/prisma.service';
import { LoginDto, RegisterDto, DeviceAuthDto } from './dto/auth.dto';

export interface JwtPayload {
  sub: string;
  email: string;
  role: string;
  type: 'user' | 'device';
}

@Injectable()
export class AuthService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly jwtService: JwtService,
    private readonly configService: ConfigService,
  ) {}

  async register(dto: RegisterDto) {
    const existingUser = await this.prisma.user.findUnique({
      where: { email: dto.email },
    });

    if (existingUser) {
      throw new ConflictException('Email already registered');
    }

    const hashedPassword = await bcrypt.hash(dto.password, 10);

    const user = await this.prisma.user.create({
      data: {
        email: dto.email,
        password: hashedPassword,
        name: dto.name,
      },
    });

    const token = this.generateUserToken(user);

    return {
      user: {
        id: user.id,
        email: user.email,
        name: user.name,
        role: user.role,
      },
      accessToken: token,
    };
  }

  async login(dto: LoginDto) {
    const user = await this.prisma.user.findUnique({
      where: { email: dto.email },
    });

    if (!user) {
      throw new UnauthorizedException('Invalid credentials');
    }

    const isPasswordValid = await bcrypt.compare(dto.password, user.password);

    if (!isPasswordValid) {
      throw new UnauthorizedException('Invalid credentials');
    }

    if (!user.isActive) {
      throw new UnauthorizedException('Account is deactivated');
    }

    const token = this.generateUserToken(user);

    return {
      user: {
        id: user.id,
        email: user.email,
        name: user.name,
        role: user.role,
      },
      accessToken: token,
    };
  }

  async authenticateDevice(dto: DeviceAuthDto) {
    let device = await this.prisma.device.findUnique({
      where: { deviceId: dto.deviceId },
    });

    if (!device) {
      // Auto-provision new device
      device = await this.prisma.device.create({
        data: {
          deviceId: dto.deviceId,
          model: dto.model,
          manufacturer: dto.manufacturer,
          osVersion: dto.osVersion,
          sdkVersion: dto.sdkVersion,
          status: 'PENDING',
        },
      });
    } else {
      // Update device info
      device = await this.prisma.device.update({
        where: { id: device.id },
        data: {
          model: dto.model,
          manufacturer: dto.manufacturer,
          osVersion: dto.osVersion,
          sdkVersion: dto.sdkVersion,
          lastSeenAt: new Date(),
          fcmToken: dto.fcmToken,
        },
      });
    }

    const token = this.generateDeviceToken(device);

    return {
      device: {
        id: device.id,
        deviceId: device.deviceId,
        status: device.status,
      },
      accessToken: token,
    };
  }

  private generateUserToken(user: { id: string; email: string; role: string }) {
    const payload: JwtPayload = {
      sub: user.id,
      email: user.email,
      role: user.role,
      type: 'user',
    };

    return this.jwtService.sign(payload);
  }

  private generateDeviceToken(device: { id: string; deviceId: string }) {
    const payload: JwtPayload = {
      sub: device.id,
      email: device.deviceId,
      role: 'device',
      type: 'device',
    };

    return this.jwtService.sign(payload, {
      secret: this.configService.get<string>('DEVICE_JWT_SECRET'),
      expiresIn: this.configService.get<string>('DEVICE_JWT_EXPIRATION', '30d'),
    });
  }

  async validateUser(payload: JwtPayload) {
    if (payload.type === 'device') {
      return this.prisma.device.findUnique({
        where: { id: payload.sub },
      });
    }

    return this.prisma.user.findUnique({
      where: { id: payload.sub },
    });
  }
}
