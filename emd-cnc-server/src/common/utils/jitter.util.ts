/**
 * Utility for adding jitter to prevent thundering herd problems.
 */
export class JitterUtil {
  /**
   * Add random jitter to a base value.
   * @param base Base value in milliseconds
   * @param jitterFactor Fraction of base to use as jitter range (0-1)
   * @returns Value with jitter applied
   */
  static addJitter(base: number, jitterFactor: number = 0.2): number {
    const jitterRange = base * jitterFactor;
    const jitter = Math.random() * jitterRange * 2 - jitterRange;
    return Math.max(0, base + jitter);
  }

  /**
   * Calculate delay for a specific slot in a time window.
   * Distributes devices evenly across the window with jitter.
   * @param totalDevices Total number of devices
   * @param windowMinutes Time window in minutes
   * @param deviceIndex Index of the current device (0-based)
   * @returns Delay in milliseconds
   */
  static calculateSlotDelay(
    totalDevices: number,
    windowMinutes: number,
    deviceIndex: number,
  ): number {
    if (totalDevices <= 1) {
      return 0;
    }

    const windowMs = windowMinutes * 60 * 1000;
    const slotSize = windowMs / totalDevices;
    const baseDelay = slotSize * deviceIndex;

    // Add up to 20% jitter within the slot
    return this.addJitter(baseDelay, 0.2);
  }

  /**
   * Exponential backoff with jitter for retries.
   * @param attempt Attempt number (0-based)
   * @param baseMs Base delay in milliseconds
   * @param maxMs Maximum delay in milliseconds
   * @returns Delay in milliseconds
   */
  static exponentialBackoff(
    attempt: number,
    baseMs: number = 1000,
    maxMs: number = 30000,
  ): number {
    const exponentialDelay = baseMs * Math.pow(2, attempt);
    const cappedDelay = Math.min(exponentialDelay, maxMs);
    return this.addJitter(cappedDelay, 0.25);
  }

  /**
   * Generate a random delay within a range.
   * @param minMs Minimum delay in milliseconds
   * @param maxMs Maximum delay in milliseconds
   * @returns Random delay in milliseconds
   */
  static randomDelay(minMs: number, maxMs: number): number {
    return minMs + Math.random() * (maxMs - minMs);
  }
}
