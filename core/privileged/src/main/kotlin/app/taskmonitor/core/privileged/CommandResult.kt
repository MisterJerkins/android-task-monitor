package app.taskmonitor.core.privileged

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** @property output what the program has printed, errors included */
@Parcelize
data class CommandResult(val exitCode: Int, val output: String) : Parcelable
