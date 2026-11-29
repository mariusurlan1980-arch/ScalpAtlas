package com.scalpatlas.app

/** Integration adapter for the existing native overlay motor.
 * Deliberately not packaged in the calibration-only Android app.
 * The caller must pass the validated live signal and fresh optical preflight.
 * No history navigation, stake edits, or automatic retries.
 */
internal class VisionLegacyDemoAdapterM5 {
  private val gate=VisionDemoExecutionM5()
  fun arm(calibrationValidated:Boolean,explicitDemoOptIn:Boolean)=gate.arm(calibrationValidated,explicitDemoOptIn)
  fun stop()=gate.stop()
  fun submit(signal:VisionDemoExecutionM5.Signal,proof:VisionDemoExecutionM5.Preflight):String {
    val now=android.os.SystemClock.elapsedRealtime()
    if(!TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
      TouchTestService.readVisibleDemoPair()!=signal.pair ||
      TouchTestService.readBrokerDemoOrder476(signal.pair)!=(109L to 92) ||
      !TouchTestService.confirmedFiveMinuteDemoExpiry465() ||
      !TouchTestService.inspectExplicitZeroOpenOnDemoChart634(proof.pkg,signal.pair))
      return "BLOCAT: PRECHECK BROKER QT DEMO"
    return gate.execute(signal,now,proof){side,pair->
      // Recheck immediately before invoking the existing one-shot motor.
      if(!TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
        TouchTestService.readVisibleDemoPair()!=pair ||
        TouchTestService.readBrokerDemoOrder476(pair)!=(109L to 92) ||
        !TouchTestService.inspectExplicitZeroOpenOnDemoChart634(proof.pkg,pair))
        "PRECHECK_NO_GESTURE: GRAFIC SCHIMBAT"
      else TouchTestService.pressVerifiedDemoStakeOnce429(side.name,pair,109L,92)
    }
  }
  fun open(receipt:VisionDemoExecutionM5.Receipt)=gate.open(receipt)
  fun close(receipt:VisionDemoExecutionM5.Receipt)=gate.close(receipt)
  fun checkTimeout(now:Long)=gate.checkTimeout(now)
}
