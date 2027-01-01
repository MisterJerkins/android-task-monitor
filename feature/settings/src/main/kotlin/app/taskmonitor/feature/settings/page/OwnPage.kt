package app.taskmonitor.feature.settings.page

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.taskmonitor.feature.settings.R
import app.base.designsystem.R as DesignR

/** Pages of this module, in the order of the list. */
internal enum class OwnPage(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    Appearance(R.string.settings_appearance, DesignR.drawable.ic_palette_fill),
    Language(R.string.settings_language, DesignR.drawable.ic_language),
    Monitoring(R.string.settings_monitoring, DesignR.drawable.ic_monitoring),
    Access(R.string.settings_access, DesignR.drawable.ic_key),
    About(R.string.settings_about, DesignR.drawable.ic_info_fill),
}

/** Everything the pages above offer. The search looks through titles and [words] people may use instead. */
internal enum class Option(val page: OwnPage, @param:StringRes val title: Int, @param:StringRes val words: Int) {
    Theme(OwnPage.Appearance, R.string.settings_theme, R.string.settings_words_theme),
    PureBlack(OwnPage.Appearance, R.string.settings_pure_black, R.string.settings_words_pure_black),
    DynamicColor(OwnPage.Appearance, R.string.settings_dynamic_color, R.string.settings_words_dynamic_color),
    ReadySchemes(OwnPage.Appearance, R.string.settings_ready_schemes, R.string.settings_words_ready_schemes),
    OwnColor(OwnPage.Appearance, R.string.settings_own_color, R.string.settings_words_own_color),
    Style(OwnPage.Appearance, R.string.settings_scheme_style, R.string.settings_words_scheme_style),
    Contrast(OwnPage.Appearance, R.string.settings_contrast, R.string.settings_words_contrast),
    LessMotion(OwnPage.Appearance, R.string.settings_less_motion, R.string.settings_words_less_motion),
    Language(OwnPage.Language, R.string.settings_language, R.string.settings_words_language),
    Speed(OwnPage.Monitoring, R.string.settings_speed, R.string.settings_words_speed),
    Groups(OwnPage.Monitoring, R.string.settings_groups, R.string.settings_words_groups),
    ConfirmApps(OwnPage.Monitoring, R.string.settings_confirm_apps, R.string.settings_words_confirm_apps),
    Root(OwnPage.Access, R.string.settings_root, R.string.settings_words_root),
    Shizuku(OwnPage.Access, R.string.settings_shizuku, R.string.settings_words_shizuku),
    Libraries(OwnPage.About, R.string.settings_libraries, R.string.settings_words_libraries),
}
