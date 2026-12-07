package np.com.miti.patro.domain.model

/**
 * Recurrence rule for a saved Bikram Sambat or Lunar Tithi event.
 */
enum class EventRecurrence(val key: String) {
    YEARLY_BS("YEARLY_BS"),
    MONTHLY_BS("MONTHLY_BS"),
    ONE_TIME("ONE_TIME"),
    YEARLY_SHRADDHA("YEARLY_SHRADDHA"),
    MONTHLY_TITHI("MONTHLY_TITHI"),
    BIWEEKLY_TITHI("BIWEEKLY_TITHI");

    val isRepeating: Boolean
        get() = this != ONE_TIME

    val isTithiBased: Boolean
        get() = this == YEARLY_SHRADDHA || this == MONTHLY_TITHI || this == BIWEEKLY_TITHI

    val isMonthlyOrFaster: Boolean
        get() = this == MONTHLY_BS || this == MONTHLY_TITHI || this == BIWEEKLY_TITHI

    companion object {
        fun fromKeyOrLegacy(
            key: String?,
            isShraddha: Boolean,
            isRepeating: Boolean
        ): EventRecurrence {
            if (!key.isNullOrBlank()) {
                entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.let { return it }
            }
            return when {
                isShraddha -> YEARLY_SHRADDHA
                !isRepeating -> ONE_TIME
                else -> YEARLY_BS
            }
        }
    }
}
