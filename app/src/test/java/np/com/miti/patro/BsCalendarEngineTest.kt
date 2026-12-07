package np.com.miti.patro

import np.com.miti.patro.data.local.EventEntity
import np.com.miti.patro.domain.engine.BsCalendarData
import np.com.miti.patro.domain.engine.BsDateConverter
import np.com.miti.patro.domain.engine.NepaliFestivals
import np.com.miti.patro.domain.engine.TithiCalculator
import np.com.miti.patro.domain.model.BsDate
import np.com.miti.patro.domain.model.EventRecurrence
import np.com.miti.patro.domain.model.MissingDayStrategy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class BsCalendarEngineTest {

    @Test
    fun anchorDateRoundTrip_isExact() {
        val anchorBs = BsDate(2000, 1, 1)
        val anchorAd = BsDateConverter.bsToAd(anchorBs)
        assertEquals(LocalDate.of(1943, 4, 14), anchorAd)
        assertEquals(anchorBs, BsDateConverter.adToBs(anchorAd))
    }

    @Test
    fun fullRangeRoundTrip_1970To2100_isLossless() {
        for (year in listOf(1970, 2000, 2050, 2081, 2082, 2083, 2084, 2085, 2090, 2100)) {
            for (month in 1..12) {
                val dim = BsCalendarData.getDaysInMonth(year, month)
                val first = BsDate(year, month, 1)
                val last = BsDate(year, month, dim)
                assertEquals(first, BsDateConverter.adToBs(BsDateConverter.bsToAd(first)))
                assertEquals(last, BsDateConverter.adToBs(BsDateConverter.bsToAd(last)))
            }
        }
    }

    @Test
    fun bhadra2084_hasSingleGaiJatraAndJanaiPurnimaOnDay1() {
        val bhadra1 = BsDate(2084, 5, 1)
        val tithi1 = TithiCalculator.calculateTithi(bhadra1)
        val fests1 = NepaliFestivals.getFestivalsForDay(bhadra1, tithi1)
        assertTrue("Bhadra 1, 2084 must be Janai Purnima", fests1.any { "Janai Purnima" in it.nameEn })

        val bhadra2 = BsDate(2084, 5, 2)
        val tithi2 = TithiCalculator.calculateTithi(bhadra2)
        val fests2 = NepaliFestivals.getFestivalsForDay(bhadra2, tithi2)
        assertTrue("Bhadra 2, 2084 must be Gai Jatra", fests2.any { "Gai Jatra" in it.nameEn })

        val bhadra31 = BsDate(2084, 5, 31)
        val tithi31 = TithiCalculator.calculateTithi(bhadra31)
        val fests31 = NepaliFestivals.getFestivalsForDay(bhadra31, tithi31)
        assertTrue("Bhadra 31, 2084 must NOT duplicate Gai Jatra", fests31.none { "Gai Jatra" in it.nameEn })
        assertTrue("Bhadra 31, 2084 must be Sorha Shraddha Starts", fests31.any { "Sorha Shraddha" in it.nameEn })
    }

    @Test
    fun hajuramaShraddha_shrawanShuklaNawami_isAlways6DaysBeforeJanaiPurnima() {
        // Created on 2083-05-05 (Bhadra 5, 2083 = Shrawan Shukla Nawami, 7 days before Janai Purnima on Bhadra 12)
        val shraddhaEvent = EventEntity(
            id = 1L,
            title = "Hajurama Shraddha",
            bsMonth = 5,
            bsDay = 5,
            startBsYear = 2083,
            isShraddha = true,
            shraddhaTithi = 9
        )

        // In 2084 BS, Janai Purnima is on Bhadra 1 (2084-05-01), so Shrawan Shukla Nawami MUST fall on Shrawan 25 (2084-04-25)!
        val occ2084 = BsDateConverter.resolveEventOccurrence(
            event = shraddhaEvent,
            targetBsYear = 2084,
            strategy = MissingDayStrategy.CLAMP_TO_LAST_DAY
        )
        assertNotNull(occ2084)
        assertEquals(BsDate(2084, 4, 25), occ2084?.targetDate)

        // Verify across 2083..2088 that it always falls 5..7 days before Janai Purnima and on Aparahna Tithi 9
        for (year in 2083..2088) {
            val occ = BsDateConverter.resolveEventOccurrence(
                event = shraddhaEvent,
                targetBsYear = year,
                strategy = MissingDayStrategy.CLAMP_TO_LAST_DAY
            )
            assertNotNull("Shraddha must resolve in $year", occ)
            val shraddhaAd = BsDateConverter.bsToAd(occ!!.targetDate)
            val tInfo = TithiCalculator.calculateTithi(occ.targetDate, shraddhaAd)
            assertEquals("Resolved day in $year must have Aparahna Shukla Nawami (9)", 9, tInfo.aparahnaTithiNumber)

            // Janai Purnima is 6 Tithis later (around 5..7 solar days later)
            val jpAd = (5..7).map { shraddhaAd.plusDays(it.toLong()) }.firstOrNull { candAd ->
                val candBs = BsDateConverter.adToBs(candAd)
                val fests = NepaliFestivals.getFestivalsForDay(candBs, TithiCalculator.calculateTithi(candBs, candAd))
                fests.any { "Janai Purnima" in it.nameEn }
            }
            assertNotNull("Janai Purnima must follow 5..7 days after Shrawan Shukla Nawami in $year", jpAd)
            val daysBeforeJp = ChronoUnit.DAYS.between(shraddhaAd, jpAd)
            assertTrue("Must be 5..7 days before Janai Purnima", daysBeforeJp in 5..7)
        }
    }

    @Test
    fun missingDay31And32_strategiesBehaveCorrectly() {
        val clamped = BsDateConverter.resolveRepeatingDate(
            originMonth = 1,
            originDay = 31,
            targetBsYear = 2000,
            strategy = MissingDayStrategy.CLAMP_TO_LAST_DAY
        )
        assertEquals(BsDate(2000, 1, 30), clamped?.targetDate)
        assertEquals(true, clamped?.wasAdjusted)

        val rolled = BsDateConverter.resolveRepeatingDate(
            originMonth = 1,
            originDay = 31,
            targetBsYear = 2000,
            strategy = MissingDayStrategy.ROLL_TO_NEXT_MONTH
        )
        assertEquals(BsDate(2000, 2, 1), rolled?.targetDate)

        val skipped = BsDateConverter.resolveRepeatingDate(
            originMonth = 1,
            originDay = 31,
            targetBsYear = 2000,
            strategy = MissingDayStrategy.SKIP_YEAR
        )
        assertNull(skipped)
    }

    @Test
    fun adhikMaas_2080_2083_2085_areAccurateAndNotSwapped() {
        // BS 2080 Adhik Shrawan
        val adhik2080 = TithiCalculator.calculateTithi(BsDate(2080, 4, 15))
        assertEquals(4, adhik2080.shuddhaLunarMonth)
        assertTrue("2080-04-15 must be Adhik Shrawan", adhik2080.isAdhikMaas)

        // BS 2083 Adhik Jestha (2083-02-03..2083-03-01) vs Shuddha Jestha (2083-03-06 Sithi Nakha)
        val adhik2083 = TithiCalculator.calculateTithi(BsDate(2083, 2, 15))
        assertEquals(2, adhik2083.shuddhaLunarMonth)
        assertTrue("2083-02-15 must be Adhik Jestha", adhik2083.isAdhikMaas)

        val shuddha2083 = TithiCalculator.calculateTithi(BsDate(2083, 3, 6))
        assertEquals(2, shuddha2083.shuddhaLunarMonth)
        assertFalse("2083-03-06 must be Shuddha Jestha", shuddha2083.isAdhikMaas)

        // BS 2085-2086 Adhik Chaitra ends on 2085-12-31 (2029-04-13 Aunsi); Shuddha Chaitra starts on 2086-01-01 (2029-04-14)
        val adhik2085 = TithiCalculator.calculateTithi(BsDate(2085, 12, 15))
        assertEquals(12, adhik2085.shuddhaLunarMonth)
        assertTrue("2085-12-15 must be Adhik Chaitra", adhik2085.isAdhikMaas)

        val adhik2085End = TithiCalculator.calculateTithi(BsDate(2085, 12, 31))
        assertEquals(12, adhik2085End.shuddhaLunarMonth)
        assertTrue("2085-12-31 (2029-04-13) must be the final day of Adhik Chaitra", adhik2085End.isAdhikMaas)

        val shuddha2086Start = TithiCalculator.calculateTithi(BsDate(2086, 1, 1))
        assertEquals(12, shuddha2086Start.shuddhaLunarMonth)
        assertFalse("2086-01-01 (2029-04-14) must be Shuddha Chaitra", shuddha2086Start.isAdhikMaas)

        val shuddha2086 = TithiCalculator.calculateTithi(BsDate(2086, 1, 5))
        assertEquals(12, shuddha2086.shuddhaLunarMonth)
        assertFalse("2086-01-05 must be Shuddha Chaitra", shuddha2086.isAdhikMaas)
    }

    @Test
    fun boundaryYears1970And2100_noFalseAdhikMaas() {
        for (d in listOf(BsDate(1970, 1, 1), BsDate(1970, 1, 15), BsDate(2100, 12, 31))) {
            val t = TithiCalculator.calculateTithi(d)
            assertFalse("$d must not be flagged as Adhik Maas", t.isAdhikMaas)
        }
    }

    @Test
    fun allShuddhaLunarMonthsPresent_includingKshayaMaasYears() {
        for (year in listOf(2001, 2020, 2039, 2058)) {
            val seenMonths = mutableSetOf<Int>()
            for (m in 1..12) {
                val dim = BsCalendarData.getDaysInMonth(year, m)
                val firstAd = BsDateConverter.bsToAd(year, m, 1)
                for (d in 1..dim) {
                    val lun = TithiCalculator.getLunationDetails(firstAd.plusDays((d - 1).toLong()))
                    if (!lun.isAdhikMaas) {
                        seenMonths.add(lun.shuddhaLunarMonth)
                        lun.kshayaLunarMonth?.let { seenMonths.add(it) }
                    }
                }
            }
            assertEquals("All 12 lunar months must occur in BS $year", (1..12).toSet(), seenMonths)
        }

        // BS 2039 must not drop Ghatasthapana across the Adhik Bhadra/Ashwin boundary
        var ghatasthapanaFound = false
        for (m in 6..7) {
            val dim = BsCalendarData.getDaysInMonth(2039, m)
            for (d in 1..dim) {
                val bs = BsDate(2039, m, d)
                val t = TithiCalculator.calculateTithi(bs)
                if (NepaliFestivals.getFestivalsForDay(bs, t).any { "Ghatasthapana" in it.nameEn }) {
                    ghatasthapanaFound = true
                }
            }
        }
        assertTrue("Ghatasthapana must occur in BS 2039", ghatasthapanaFound)
    }

    @Test
    fun bs2083VerifiedFestivals_andGregorianFixedHolidays_areAccurate() {
        fun namesAt(y: Int, m: Int, d: Int): List<String> {
            val bs = BsDate(y, m, d)
            return NepaliFestivals.getFestivalsForDay(bs, TithiCalculator.calculateTithi(bs)).map { it.nameEn }
        }

        assertTrue(namesAt(2083, 1, 4).any { "Mata Tirtha Aunsi" in it })
        assertTrue(namesAt(2083, 1, 7).any { "Akshaya Tritiya" in it })
        assertTrue(namesAt(2083, 2, 3).any { "Adhik Maas" in it })
        assertTrue(namesAt(2083, 3, 6).any { "Sithi Nakha" in it })
        assertTrue(namesAt(2083, 4, 9).any { "Harishayani" in it })
        assertTrue(namesAt(2083, 4, 13).any { "Guru Purnima" in it })
        assertTrue(namesAt(2083, 5, 1).any { "Nag Panchami" in it })
        assertTrue(namesAt(2083, 8, 4).any { "Haribodhini" in it })
        assertTrue(namesAt(2083, 8, 28).any { "Vivaha Panchami" in it })

        // Verify true Udaya (exact sunrise) Tithis in BS 2083 against Hamro Patro / Nepal Panchanga:
        // Baisakh 22 (May 5, 2026): Krishna Tritiya active at sunrise (ends ~05:41 AM)
        assertEquals(18, TithiCalculator.calculateTithi(BsDate(2083, 1, 22)).number)
        // Kartik 10 (Oct 27, 2026): Krishna Pratipada active at sunrise (ends ~07:19 AM), Dwitiya Kshaya
        val kar10 = TithiCalculator.calculateTithi(BsDate(2083, 7, 10))
        assertEquals(16, kar10.number)
        assertEquals(17, kar10.kshayaTithiNumber)
        // Mangsir 1..8, 2083 (Nov 17..24, 2026): exact Udaya Tithis
        assertEquals(8, TithiCalculator.calculateTithi(BsDate(2083, 8, 1)).number)
        assertEquals(9, TithiCalculator.calculateTithi(BsDate(2083, 8, 2)).number)
        assertEquals(9, TithiCalculator.calculateTithi(BsDate(2083, 8, 3)).number)
        assertEquals(10, TithiCalculator.calculateTithi(BsDate(2083, 8, 4)).number)
        val man5 = TithiCalculator.calculateTithi(BsDate(2083, 8, 5))
        assertEquals(11, man5.number)
        assertEquals(12, man5.kshayaTithiNumber)
        assertEquals(15, TithiCalculator.calculateTithi(BsDate(2083, 8, 8)).number)
        // Mangsir 12 (Nov 28, 2026): Krishna Chaturthi active at sunrise (ends ~06:57 AM), Panchami Kshaya
        val man12 = TithiCalculator.calculateTithi(BsDate(2083, 8, 12))
        assertEquals(19, man12.number)
        assertEquals(20, man12.kshayaTithiNumber)
        // Mangsir 23 & 24, 2083: Pratipada Vriddhi
        assertEquals(1, TithiCalculator.calculateTithi(BsDate(2083, 8, 23)).number)
        assertEquals(1, TithiCalculator.calculateTithi(BsDate(2083, 8, 24)).number)
        // Poush 9 (Dec 24, 2026 - Yomari Punhi / Dhanya Purnima): Shukla Purnima at sunrise & Thinla Thwa
        val pou9Ad = LocalDate.of(2026, 12, 24)
        val pou9 = TithiCalculator.calculateTithi(BsDate(2083, 9, 9), pou9Ad)
        assertEquals(15, pou9.number)
        assertNull("Poush 8 must not steal Purnima as a fake Kshaya", TithiCalculator.calculateTithi(BsDate(2083, 9, 8)).kshayaTithiNumber)
        assertEquals("Thwa", TithiCalculator.calculateDailyPanchanga(pou9Ad, pou9).nepalSambatPakshaEn)
        // Magh 5 (Jan 19, 2027): Shukla Ekadashi at sunrise
        assertEquals(11, TithiCalculator.calculateTithi(BsDate(2083, 10, 5)).number)

        // Verify exact Tithi start/end time span for Mangsir 4, 2083 (Nov 20, 2026 Ekadashi: ~07:33 -> Nov 21 ~06:48)
        val man4Ad = LocalDate.of(2026, 11, 20)
        val span = TithiCalculator.calculateTithiTimeSpan(man4Ad, 11)
        assertEquals(man4Ad, span.startAdDate)
        assertEquals(7, span.startHour)
        assertTrue("Ekadashi start minute ${span.startMinute} expected near 33", span.startMinute in 28..38)
        assertEquals(man4Ad.plusDays(1), span.endAdDate)
        assertEquals(6, span.endHour)
        assertTrue("Ekadashi end minute ${span.endMinute} expected near 48", span.endMinute in 43..53)

        // May 1, 2024 falls on Baisakh 19, 2081 BS (NOT Baisakh 18)
        assertTrue(namesAt(2081, 1, 19).any { "Labour Day" in it })
        assertTrue(namesAt(2081, 1, 18).none { "Labour Day" in it })

        // March 8, 2028 falls on Falgun 25, 2084 BS
        assertTrue(namesAt(2084, 11, 25).any { "Women's Day" in it })
    }

    @Test
    fun pradoshAndNishitaFestivals_matchPanchanga() {
        fun namesAt(y: Int, m: Int, d: Int): List<String> {
            val bs = BsDate(y, m, d)
            return NepaliFestivals.getFestivalsForDay(bs, TithiCalculator.calculateTithi(bs)).map { it.nameEn }
        }

        // BS 2081 evening/midnight festivals
        assertTrue(namesAt(2081, 5, 10).any { "Janmashtami" in it })
        assertTrue(namesAt(2081, 7, 15).any { "Laxmi Puja" in it })
        assertTrue(namesAt(2081, 11, 14).any { "Maha Shivaratri" in it })
        assertTrue(namesAt(2081, 11, 29).any { "Holi - Hills" in it })
        assertTrue(namesAt(2081, 12, 1).any { "Holi - Terai" in it })

        // BS 2084 evening/midnight festivals
        assertTrue(namesAt(2084, 5, 8).any { "Janmashtami" in it })
        assertTrue(namesAt(2084, 11, 11).any { "Maha Shivaratri" in it })
    }

    @Test
    fun chaitraAmantaShraddha_multiOccurrenceAndZeroBrokenGaps() {
        val chaitraAshtami = EventEntity(
            id = 2L,
            title = "Chaitra Shukla Ashtami Shraddha",
            bsMonth = 12,
            bsDay = 11,
            startBsYear = 2082,
            isShraddha = true,
            shraddhaTithi = 8
        )

        val occ2083 = BsDateConverter.resolveEventOccurrencesInBsYear(
            chaitraAshtami, 2083, MissingDayStrategy.CLAMP_TO_LAST_DAY
        )
        assertTrue("Chaitra Amanta cannot occur in Adhik BS 2083", occ2083.isEmpty())

        val occ2084 = BsDateConverter.resolveEventOccurrencesInBsYear(
            chaitraAshtami, 2084, MissingDayStrategy.CLAMP_TO_LAST_DAY
        )
        assertEquals(2, occ2084.size)
        assertEquals(BsDate(2084, 1, 1), occ2084[0].targetDate)
        assertEquals(BsDate(2084, 12, 20), occ2084[1].targetDate)

        val allAdDates = mutableListOf<LocalDate>()
        for (y in 2082..2091) {
            for (occ in BsDateConverter.resolveEventOccurrencesInBsYear(chaitraAshtami, y, MissingDayStrategy.CLAMP_TO_LAST_DAY)) {
                allAdDates.add(BsDateConverter.bsToAd(occ.targetDate))
            }
        }
        assertEquals(9, allAdDates.size)
        for (i in 1 until allAdDates.size) {
            val gap = ChronoUnit.DAYS.between(allAdDates[i - 1], allAdDates[i])
            assertTrue("Lunar year gap $gap out of bounds [350..390]", gap in 350..390)
        }

        // Chaitra Shukla Pratipada (lm=12, t=1) at end of BS 2039
        val chaitraPratipada = EventEntity(
            id = 3L,
            title = "Chaitra Pratipada Shraddha",
            bsMonth = 12,
            bsDay = 13,
            startBsYear = 2038,
            isShraddha = true,
            shraddhaTithi = 1
        )
        val occ2039 = BsDateConverter.resolveEventOccurrencesInBsYear(
            chaitraPratipada, 2039, MissingDayStrategy.CLAMP_TO_LAST_DAY
        )
        assertEquals(listOf(BsDate(2039, 12, 30)), occ2039.map { it.targetDate })
    }

    @Test
    fun jesthaShraddhaIn2083_andPurnimantaHelpers() {
        val jesthaShasthi = EventEntity(
            id = 4L,
            title = "Jestha Shukla Shasthi Shraddha",
            bsMonth = 2,
            bsDay = 18,
            startBsYear = 2082,
            isShraddha = true,
            shraddhaTithi = 6
        )
        val occ2083 = BsDateConverter.resolveEventOccurrence(
            jesthaShasthi, 2083, MissingDayStrategy.CLAMP_TO_LAST_DAY
        )
        assertEquals(BsDate(2083, 3, 6), occ2083?.targetDate)

        for (amanta in 1..12) {
            for (tithi in 1..30) {
                val purnimanta = TithiCalculator.amantaToPurnimantaMonth(amanta, tithi)
                val roundTrip = TithiCalculator.purnimantaToAmantaMonth(purnimanta, tithi)
                assertEquals("Round-trip failed for amanta=$amanta tithi=$tithi", amanta, roundTrip)
            }
        }

        for (amanta in 1..12) {
            for (tithi in listOf(1, 15, 16, 30)) {
                val anchor = BsDateConverter.findAnchorDateForShraddha(amanta, tithi, 2083)
                val probe = EventEntity(
                    title = "Probe",
                    bsMonth = anchor.month,
                    bsDay = anchor.day,
                    startBsYear = anchor.year,
                    isShraddha = true,
                    shraddhaTithi = tithi
                )
                assertEquals(
                    "Anchor $anchor for (amanta=$amanta, tithi=$tithi) resolved wrong lunar month",
                    amanta,
                    BsDateConverter.getShraddhaLunarMonth(probe)
                )
            }
        }
    }

    @Test
    fun oneTimeEvent_onlyOccursInStartBsYear() {
        val oneTime = EventEntity(
            id = 5L,
            title = "Passport Appointment",
            bsMonth = 8,
            bsDay = 12,
            startBsYear = 2083,
            isRepeating = false
        )
        val occ2083 = BsDateConverter.resolveEventOccurrencesInBsYear(oneTime, 2083, MissingDayStrategy.CLAMP_TO_LAST_DAY)
        val occ2084 = BsDateConverter.resolveEventOccurrencesInBsYear(oneTime, 2084, MissingDayStrategy.CLAMP_TO_LAST_DAY)
        assertEquals(listOf(BsDate(2083, 8, 12)), occ2083.map { it.targetDate })
        assertTrue("One-time event must not repeat in 2084", occ2084.isEmpty())
    }

    @Test
    fun diffBsDates_andDailyPanchanga_areAccurate() {
        val diff = BsDateConverter.diffBsDates(BsDate(2058, 8, 4), BsDate(2083, 8, 4))
        assertEquals(25, diff.years)
        assertEquals(0, diff.months)
        assertEquals(0, diff.days)
        assertTrue("25 years must be around 9131 days", diff.totalDays in 9125L..9138L)

        // Mangsir 4, 2083 (Nov 20, 2026) -> Nepal Sambat 1147 Kachhala Thwa
        val man4Ad = LocalDate.of(2026, 11, 20)
        val p4 = TithiCalculator.calculateDailyPanchanga(man4Ad)
        assertEquals(1147, p4.nepalSambatYear)
        assertEquals("Kachhala", p4.nepalSambatMonthEn)
        assertEquals("Thwa", p4.nepalSambatPakshaEn)
        assertEquals(6, p4.sunriseHour)
        assertEquals(17, p4.sunsetHour)
        assertTrue("Nakshatra index must be 1..27", p4.nakshatraNumber in 1..27)

        // Mangsir 23, 2083 (Dec 9, 2026) -> Nepal Sambat 1147 Thinla Thwa
        val man23Ad = LocalDate.of(2026, 12, 9)
        val p23 = TithiCalculator.calculateDailyPanchanga(man23Ad)
        assertEquals(1147, p23.nepalSambatYear)
        assertEquals("Thinla", p23.nepalSambatMonthEn)
        assertEquals("Thwa", p23.nepalSambatPakshaEn)

        // diffBsDates edge case: borrowing across a 29-day month when start day is 32
        val borrowDiff = BsDateConverter.diffBsDates(BsDate(2083, 3, 32), BsDate(2083, 9, 1))
        assertEquals(0, borrowDiff.years)
        assertEquals(4, borrowDiff.months)
        assertEquals(28, borrowDiff.days)
        assertTrue("totalDays must match exact AD span", borrowDiff.totalDays > 150L)
    }

    @Test
    fun bs2085To2100_leapCycleAndBaisakh1Dates_areAstronomicallyAligned() {
        assertEquals(366, BsCalendarData.getDaysInYear(2085))
        assertEquals(LocalDate.of(2028, 4, 13), BsDateConverter.bsToAd(2085, 1, 1))
        assertEquals(LocalDate.of(2029, 4, 14), BsDateConverter.bsToAd(2086, 1, 1))
        assertEquals(LocalDate.of(2030, 4, 14), BsDateConverter.bsToAd(2087, 1, 1))
        assertEquals(LocalDate.of(2031, 4, 14), BsDateConverter.bsToAd(2088, 1, 1))
        assertEquals(LocalDate.of(2032, 4, 13), BsDateConverter.bsToAd(2089, 1, 1))
        assertEquals(366, BsCalendarData.getDaysInYear(2089))
        assertEquals(LocalDate.of(2033, 4, 14), BsDateConverter.bsToAd(2090, 1, 1))
        assertEquals(LocalDate.of(2036, 4, 13), BsDateConverter.bsToAd(2093, 1, 1))
        assertEquals(366, BsCalendarData.getDaysInYear(2093))
        assertEquals(LocalDate.of(2040, 4, 14), BsDateConverter.bsToAd(2097, 1, 1))
        assertEquals(LocalDate.of(2043, 4, 14), BsDateConverter.bsToAd(2100, 1, 1))

        for (y in BsCalendarData.MIN_YEAR..BsCalendarData.MAX_YEAR) {
            val total = BsCalendarData.getDaysInYear(y)
            assertTrue("BS $y total days $total must be 365 or 366", total in 365..366)
            val b1 = BsDateConverter.bsToAd(y, 1, 1)
            assertEquals("BS $y Baisakh 1 must be in April", 4, b1.monthValue)
            assertTrue("BS $y Baisakh 1 ($b1) must fall on April 13 or 14", b1.dayOfMonth in 13..14)
        }
    }

    @Test
    fun monthlyBsRecurrence_respectsStartMonthAndMissingDayStrategies() {
        val rent = EventEntity(
            id = 10L,
            title = "House Rent",
            bsMonth = 8,
            bsDay = 1,
            startBsYear = 2083,
            isRepeating = true,
            recurrence = EventRecurrence.MONTHLY_BS.key
        )
        val occ2083 = BsDateConverter.resolveEventOccurrencesInBsYear(rent, 2083, MissingDayStrategy.CLAMP_TO_LAST_DAY)
        assertEquals(listOf(8, 9, 10, 11, 12), occ2083.map { it.targetDate.month })
        assertTrue(occ2083.all { it.targetDate.day == 1 })

        val occ2084 = BsDateConverter.resolveEventOccurrencesInBsYear(rent, 2084, MissingDayStrategy.CLAMP_TO_LAST_DAY)
        assertEquals((1..12).toList(), occ2084.map { it.targetDate.month })
        assertTrue(BsDateConverter.resolveEventOccurrencesInBsYear(rent, 2082, MissingDayStrategy.CLAMP_TO_LAST_DAY).isEmpty())

        // Day 31 across BS 2083: Mangsir(29) & Magh(29) clamp or skip cleanly
        val day31 = EventEntity(
            id = 11L,
            title = "Month End Billing",
            bsMonth = 1,
            bsDay = 31,
            startBsYear = 2083,
            isRepeating = true,
            recurrence = EventRecurrence.MONTHLY_BS.key
        )
        val clamped = BsDateConverter.resolveEventOccurrencesInBsYear(day31, 2083, MissingDayStrategy.CLAMP_TO_LAST_DAY)
        assertEquals(12, clamped.size)
        assertEquals(BsDate(2083, 8, 29), clamped.first { it.targetDate.month == 8 }.targetDate)
        assertTrue(clamped.first { it.targetDate.month == 8 }.wasAdjusted)

        val skipped = BsDateConverter.resolveEventOccurrencesInBsYear(day31, 2083, MissingDayStrategy.SKIP_YEAR)
        // BS 2083 months with >= 31 days: Baisakh(31), Jestha(31), Ashadh(32), Shrawan(31), Bhadra(31), Ashwin(31) = 6 months
        assertEquals(listOf(1, 2, 3, 4, 5, 6), skipped.map { it.targetDate.month })
    }

    @Test
    fun monthlyAndBiweeklyTithiRecurrence_matchLunationsWithoutDuplicates() {
        // Monthly Purnima (15) across BS 2083 (12 Purnimas: May 1, 2026..Mar 22, 2027) and BS 2084 (13 Purnimas: Apr 21, 2027..Apr 10, 2028)
        val purnimaVrata = EventEntity(
            id = 12L,
            title = "Purnima Vrata",
            bsMonth = 1,
            bsDay = 1,
            startBsYear = 2083,
            isShraddha = false,
            shraddhaTithi = 15,
            isRepeating = true,
            recurrence = EventRecurrence.MONTHLY_TITHI.key
        )
        val purnimas2083 = BsDateConverter.resolveEventOccurrencesInBsYear(purnimaVrata, 2083, MissingDayStrategy.CLAMP_TO_LAST_DAY)
        assertEquals("BS 2083 solar year contains 12 Purnimas", 12, purnimas2083.size)
        val purnimas2084 = BsDateConverter.resolveEventOccurrencesInBsYear(purnimaVrata, 2084, MissingDayStrategy.CLAMP_TO_LAST_DAY)
        assertEquals("BS 2084 solar year contains 13 Purnimas", 13, purnimas2084.size)
        // Verify consecutive Purnimas are 28..31 days apart (never duplicated on Vriddhi)
        for (i in 1 until purnimas2084.size) {
            val gap = ChronoUnit.DAYS.between(
                BsDateConverter.bsToAd(purnimas2084[i - 1].targetDate),
                BsDateConverter.bsToAd(purnimas2084[i].targetDate)
            )
            assertTrue("Purnima gap $gap must be 28..31 days", gap in 28L..31L)
        }

        // Biweekly Ekadashi (both Shukla 11 and Krishna 26) across BS 2084
        val ekadashiVrata = EventEntity(
            id = 13L,
            title = "Ekadashi Vrata",
            bsMonth = 1,
            bsDay = 1,
            startBsYear = 2084,
            isShraddha = false,
            shraddhaTithi = 11,
            isRepeating = true,
            recurrence = EventRecurrence.BIWEEKLY_TITHI.key
        )
        val ekadashis2084 = BsDateConverter.resolveEventOccurrencesInBsYear(ekadashiVrata, 2084, MissingDayStrategy.CLAMP_TO_LAST_DAY)
        assertTrue("BS 2084 must have 24 or 25 Ekadashis, got ${ekadashis2084.size}", ekadashis2084.size in 24..25)
        for (i in 1 until ekadashis2084.size) {
            val gap = ChronoUnit.DAYS.between(
                BsDateConverter.bsToAd(ekadashis2084[i - 1].targetDate),
                BsDateConverter.bsToAd(ekadashis2084[i].targetDate)
            )
            assertTrue("Ekadashi gap $gap must be 13..17 days", gap in 13L..17L)
        }

        // Legacy recurrence inference stays 100% backwards-compatible
        assertEquals(EventRecurrence.YEARLY_SHRADDHA, EventEntity(title = "S", bsMonth = 1, bsDay = 1, startBsYear = 2083, isShraddha = true).effectiveRecurrence)
        assertEquals(EventRecurrence.ONE_TIME, EventEntity(title = "O", bsMonth = 1, bsDay = 1, startBsYear = 2083, isRepeating = false).effectiveRecurrence)
        assertEquals(EventRecurrence.YEARLY_BS, EventEntity(title = "Y", bsMonth = 1, bsDay = 1, startBsYear = 2083).effectiveRecurrence)
    }

    @Test
    fun tithiCalculatorCaches_stayStrictlyBoundedAcrossManyYears() {
        TithiCalculator.clearCaches()
        val start = LocalDate.of(2020, 1, 1)
        for (i in 0 until 2600) {
            TithiCalculator.calculateTithiAtSunrise(start.plusDays(i.toLong()))
        }
        val sizes = TithiCalculator.cacheSizes()
        assertTrue("tithi cache exceeded bound: ${sizes["tithi"]}", (sizes["tithi"] ?: 0) <= TithiCalculator.MAX_TITHI_CACHE_SIZE)
        assertTrue("rawSunrise cache exceeded bound: ${sizes["rawSunrise"]}", (sizes["rawSunrise"] ?: 0) <= TithiCalculator.MAX_RAW_SUNRISE_CACHE_SIZE)
        assertTrue("lunation cache exceeded bound: ${sizes["lunation"]}", (sizes["lunation"] ?: 0) <= TithiCalculator.MAX_LUNATION_DETAILS_CACHE_SIZE)
        assertTrue("sunriseSunset cache exceeded bound: ${sizes["sunriseSunset"]}", (sizes["sunriseSunset"] ?: 0) <= TithiCalculator.MAX_SUNRISE_SUNSET_CACHE_SIZE)
    }
}
