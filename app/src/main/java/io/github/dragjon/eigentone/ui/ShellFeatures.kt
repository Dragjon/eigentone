package io.github.dragjon.eigentone.ui

import androidx.annotation.StringRes
import io.github.dragjon.eigentone.R

/**
 * What shell access adds, in one place, so the welcome and anything else that lists it stay in step as features are
 * added. Grouped, a short title and one line each, so the list stays short to read (user feedback: thirteen titled
 * features was too cluttered). A new feature goes into its group's line.
 */
object ShellFeatures {
    class Group(@StringRes val title: Int, @StringRes val body: Int)

    val all = listOf(
        Group(R.string.shell_group_sound_title, R.string.shell_group_sound_body),
        Group(R.string.shell_group_apps_title, R.string.shell_group_apps_body),
        Group(R.string.shell_group_bluetooth_title, R.string.shell_group_bluetooth_body),
        Group(R.string.shell_group_handy_title, R.string.shell_group_handy_body),
    )
}
