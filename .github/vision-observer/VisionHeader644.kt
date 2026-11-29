package com.scalpatlas.app
/** Rotation may use independently identified broker controls, but order
 * entry still requires all original chart and trade preflight checks. */
internal object VisionHeader644 {
  fun account(ocrDemo:Boolean,ocrReal:Boolean,nativeDemo:Boolean)=!ocrReal && (ocrDemo || nativeDemo)
  fun payout(a:Int?,b:Int?):Int?=when{
    a!=null && b!=null && a!=b -> null
    else -> a ?: b
  }
  fun pair(a:String?,b:String?):String?=when{
    a!=null && b!=null && a!=b -> null
    else -> a ?: b
  }
}
