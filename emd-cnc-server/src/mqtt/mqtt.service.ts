import {
  Injectable,
  OnModuleInit,
  OnModuleDestroy,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import * as mqtt from 'mqtt';
import { LwtHandler } from './handlers/lwt.handler';

export interface MqttMessage {
  topic: string;
  payload: string | Buffer;
  qos?: 0 | 1 | 2;
  retain?: boolean;
}

@Injectable()
export class MqttService implements OnModuleInit, OnModuleDestroy {
  private client: mqtt.MqttClient | null = null;
  private readonly subscriptions = new Map<
    string,
    ((topic: string, payload: Buffer) => void)[]
  >();

  constructor(
    private readonly configService: ConfigService,
    private readonly lwtHandler: LwtHandler,
  ) {}

  async onModuleInit() {
    const brokerUrl = this.configService.get<string>('MQTT_BROKER_URL');

    if (!brokerUrl) {
      console.log('MQTT_BROKER_URL not configured, MQTT disabled');
      return;
    }

    try {
      await this.connect(brokerUrl);
    } catch (error) {
      console.error('Failed to connect to MQTT broker:', error);
    }
  }

  async onModuleDestroy() {
    await this.disconnect();
  }

  private async connect(brokerUrl: string): Promise<void> {
    return new Promise((resolve, reject) => {
      const username = this.configService.get<string>('MQTT_USERNAME');
      const password = this.configService.get<string>('MQTT_PASSWORD');

      this.client = mqtt.connect(brokerUrl, {
        username: username || undefined,
        password: password || undefined,
        clientId: `edm-server-${Date.now()}`,
        clean: true,
        reconnectPeriod: 5000,
        connectTimeout: 30000,
      });

      this.client.on('connect', () => {
        console.log('Connected to MQTT broker');
        this.setupSubscriptions();
        resolve();
      });

      this.client.on('error', (error) => {
        console.error('MQTT error:', error);
      });

      this.client.on('reconnect', () => {
        console.log('Reconnecting to MQTT broker...');
      });

      this.client.on('close', () => {
        console.log('MQTT connection closed');
      });

      this.client.on('message', (topic, payload) => {
        this.handleMessage(topic, payload);
      });

      // Timeout connection attempt
      setTimeout(() => {
        if (!this.client?.connected) {
          reject(new Error('MQTT connection timeout'));
        }
      }, 30000);
    });
  }

  private setupSubscriptions() {
    if (!this.client) return;

    // Subscribe to device status updates
    this.client.subscribe('edm/devices/+/status', { qos: 1 });

    // Subscribe to command acknowledgments
    this.client.subscribe('edm/devices/+/ack', { qos: 1 });

    // Subscribe to LWT (Last Will Testament) messages
    this.client.subscribe('edm/devices/+/lwt', { qos: 1 });

    // Subscribe to telemetry
    this.client.subscribe('edm/devices/+/telemetry', { qos: 0 });

    console.log('MQTT subscriptions set up');
  }

  private handleMessage(topic: string, payload: Buffer) {
    const topicParts = topic.split('/');

    // Handle LWT messages
    if (topic.match(/^edm\/devices\/[^/]+\/lwt$/)) {
      const deviceId = topicParts[2];
      this.lwtHandler.handleLwt(deviceId, payload.toString());
      return;
    }

    // Handle status updates
    if (topic.match(/^edm\/devices\/[^/]+\/status$/)) {
      const deviceId = topicParts[2];
      console.log(`Device status update from ${deviceId}:`, payload.toString());
      return;
    }

    // Handle command acknowledgments
    if (topic.match(/^edm\/devices\/[^/]+\/ack$/)) {
      const deviceId = topicParts[2];
      console.log(`Command ack from ${deviceId}:`, payload.toString());
      return;
    }

    // Handle telemetry
    if (topic.match(/^edm\/devices\/[^/]+\/telemetry$/)) {
      // Telemetry is usually handled via HTTP for persistence
      return;
    }

    // Notify custom subscribers
    const handlers = this.subscriptions.get(topic);
    if (handlers) {
      handlers.forEach((handler) => handler(topic, payload));
    }
  }

  async disconnect(): Promise<void> {
    if (this.client) {
      return new Promise((resolve) => {
        this.client?.end(false, {}, () => {
          this.client = null;
          resolve();
        });
      });
    }
  }

  async publish(topic: string, message: string, options?: { qos?: 0 | 1 | 2; retain?: boolean }): Promise<void> {
    if (!this.client?.connected) {
      throw new Error('MQTT client not connected');
    }

    return new Promise((resolve, reject) => {
      this.client?.publish(
        topic,
        message,
        {
          qos: options?.qos || 1,
          retain: options?.retain || false,
        },
        (error) => {
          if (error) {
            reject(error);
          } else {
            resolve();
          }
        },
      );
    });
  }

  subscribe(
    topic: string,
    handler: (topic: string, payload: Buffer) => void,
  ) {
    if (!this.subscriptions.has(topic)) {
      this.subscriptions.set(topic, []);
      this.client?.subscribe(topic, { qos: 1 });
    }

    this.subscriptions.get(topic)?.push(handler);
  }

  unsubscribe(topic: string) {
    this.subscriptions.delete(topic);
    this.client?.unsubscribe(topic);
  }

  isConnected(): boolean {
    return this.client?.connected ?? false;
  }
}
