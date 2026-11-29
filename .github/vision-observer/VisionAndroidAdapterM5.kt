package com.scalpatlas.app

import android.graphics.Bitmap

/** Adapter called by a future MediaProjection observer after OCR and chart
 * calibration. It has no permission to touch, change stakes or place orders.
 * Keep it separate from the old rotation/stake-edit service.
 */
internal class VisionAndroidAdapterM5 {
  private val bridge=VisionLiveBridgeM5()
  fun observe(bitmap:Bitmap, chart:VisionLiveBridgeM5.Chart):VisionLiveBridgeM5.Status {
    check(!bitmap.isRecycled)
    return bridge.onFrame(chart,bitmap.width,bitmap.height,bitmap::getPixel)
  }
  fun records()=bridge.records()
}
