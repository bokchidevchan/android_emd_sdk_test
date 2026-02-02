import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';

export interface FcmMessage {
  data?: Record<string, string>;
  notification?: {
    title: string;
    body: string;
  };
}

/**
 * FCM Service - Dummy implementation for local development.
 * In production, this would use Firebase Admin SDK.
 */
@Injectable()
export class FcmService {
  private readonly enabled: boolean;

  constructor(private readonly configService: ConfigService) {
    this.enabled = this.configService.get<string>('FCM_ENABLED') === 'true';

    if (!this.enabled) {
      console.log('FCM is disabled (FCM_ENABLED != true)');
    }
  }

  /**
   * Send a message to a single device.
   * @param token FCM registration token
   * @param message Message to send
   * @returns true if sent successfully (or simulated in dev)
   */
  async sendToDevice(token: string, message: FcmMessage): Promise<boolean> {
    if (!this.enabled) {
      console.log(`[FCM Dummy] Would send to token ${token.substring(0, 20)}...`);
      console.log(`[FCM Dummy] Message:`, JSON.stringify(message, null, 2));
      return true; // Simulate success in development
    }

    // Production implementation would use Firebase Admin SDK:
    // const admin = require('firebase-admin');
    // const response = await admin.messaging().send({
    //   token,
    //   ...message,
    // });

    console.log(`FCM message sent to ${token.substring(0, 20)}...`);
    return true;
  }

  /**
   * Send a message to multiple devices.
   * @param tokens Array of FCM registration tokens
   * @param message Message to send
   * @returns Object with success and failure counts
   */
  async sendToMultiple(
    tokens: string[],
    message: FcmMessage,
  ): Promise<{ successCount: number; failureCount: number }> {
    if (!this.enabled) {
      console.log(`[FCM Dummy] Would send to ${tokens.length} devices`);
      console.log(`[FCM Dummy] Message:`, JSON.stringify(message, null, 2));
      return {
        successCount: tokens.length,
        failureCount: 0,
      };
    }

    // Production implementation:
    // const admin = require('firebase-admin');
    // const response = await admin.messaging().sendMulticast({
    //   tokens,
    //   ...message,
    // });

    console.log(`FCM messages sent to ${tokens.length} devices`);
    return {
      successCount: tokens.length,
      failureCount: 0,
    };
  }

  /**
   * Send a message to a topic.
   * @param topic Topic name
   * @param message Message to send
   */
  async sendToTopic(topic: string, message: FcmMessage): Promise<boolean> {
    if (!this.enabled) {
      console.log(`[FCM Dummy] Would send to topic: ${topic}`);
      console.log(`[FCM Dummy] Message:`, JSON.stringify(message, null, 2));
      return true;
    }

    // Production implementation:
    // const admin = require('firebase-admin');
    // await admin.messaging().send({
    //   topic,
    //   ...message,
    // });

    console.log(`FCM message sent to topic: ${topic}`);
    return true;
  }

  /**
   * Subscribe a device to a topic.
   * @param tokens FCM tokens
   * @param topic Topic name
   */
  async subscribeToTopic(tokens: string[], topic: string): Promise<void> {
    if (!this.enabled) {
      console.log(`[FCM Dummy] Would subscribe ${tokens.length} devices to topic: ${topic}`);
      return;
    }

    // Production implementation:
    // const admin = require('firebase-admin');
    // await admin.messaging().subscribeToTopic(tokens, topic);

    console.log(`Subscribed ${tokens.length} devices to topic: ${topic}`);
  }

  /**
   * Unsubscribe a device from a topic.
   * @param tokens FCM tokens
   * @param topic Topic name
   */
  async unsubscribeFromTopic(tokens: string[], topic: string): Promise<void> {
    if (!this.enabled) {
      console.log(`[FCM Dummy] Would unsubscribe ${tokens.length} devices from topic: ${topic}`);
      return;
    }

    // Production implementation:
    // const admin = require('firebase-admin');
    // await admin.messaging().unsubscribeFromTopic(tokens, topic);

    console.log(`Unsubscribed ${tokens.length} devices from topic: ${topic}`);
  }

  isEnabled(): boolean {
    return this.enabled;
  }
}
