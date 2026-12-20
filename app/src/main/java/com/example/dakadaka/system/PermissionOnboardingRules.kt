package com.example.dakadaka.system

/**
 * v0.9.7：首次进入的一站式核心权限引导纯逻辑。
 * - 加载中不弹；已完成过不弹；全部就绪不打扰；
 * - 各品牌后台耗电说明直白给出真实可找到的菜单路径。
 */
object PermissionOnboardingRules {

    fun shouldShowOnboarding(isLoading: Boolean, onboardingDone: Boolean, allReady: Boolean): Boolean =
        !isLoading && !onboardingDone && !allReady

    fun brandPowerHint(brand: OemBrand): String = when (brand) {
        OemBrand.VIVO -> "在「电量 → 后台电量管理」中找到鹦鹉打卡，改为「允许后台耗电」（关闭默认的智能控制）"
        OemBrand.XIAOMI -> "在「省电策略」中改为「无限制」，并开启「自启动」"
        OemBrand.OPPO -> "在「耗电管理」中开启「允许完全后台行为」与「允许自启动」"
        OemBrand.HUAWEI_HONOR -> "在「应用启动管理」中改为「手动管理」并全开三项"
        OemBrand.SAMSUNG -> "在「电池 → 后台使用限制」中设为「不受限制」"
        OemBrand.GENERIC -> "在「电池」中将本应用设为「不受限制」"
    }

    /** v0.9.8：权限引导弹窗里的一行精简路径。 */
    fun brandPowerShortHint(brand: OemBrand): String = when (brand) {
        OemBrand.VIVO -> "电量 → 后台电量管理 → 允许后台耗电"
        OemBrand.XIAOMI -> "省电策略 → 无限制，并开启自启动"
        OemBrand.OPPO -> "耗电管理 → 允许完全后台行为与自启动"
        OemBrand.HUAWEI_HONOR -> "应用启动管理 → 手动管理并全开三项"
        OemBrand.SAMSUNG -> "电池 → 后台使用限制 → 不受限制"
        OemBrand.GENERIC -> "电池 → 本应用设为不受限制"
    }
}