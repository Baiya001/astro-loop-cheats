package com.astroloop.game.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import com.astroloop.game.core.DebugActionDispatch
import com.astroloop.game.core.GameConfig
import com.astroloop.game.core.GameState
import com.astroloop.game.data.WeaponDefinitions
import com.astroloop.game.data.PassiveDefinitions
import com.astroloop.game.data.DesertDefinitions

class DebugMenuRenderer {
    private val bgPaint = Paint().apply {
        color = 0xCC000000.toInt()
        style = Paint.Style.FILL
    }
    private val titlePaint = Paint().apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 30f
        isAntiAlias = true
        typeface = FontManager.getBold()
        textAlign = Paint.Align.CENTER
    }
    private val btnFillPaint = Paint().apply {
        style = Paint.Style.FILL
    }
    private val btnStrokePaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val btnTextPaint = Paint().apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 13f
        isAntiAlias = true
        typeface = FontManager.getBold()
        textAlign = Paint.Align.CENTER
    }
    private val btnNumPaint = Paint().apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 18f
        isAntiAlias = true
        typeface = FontManager.getBold()
        textAlign = Paint.Align.CENTER
    }
    private val closeBtnPaint = Paint().apply {
        style = Paint.Style.FILL
    }
    private val closeStrokePaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val closeTextPaint = Paint().apply {
        color = 0xFFCCCCCC.toInt()
        textSize = 20f
        isAntiAlias = true
        typeface = FontManager.getBold()
        textAlign = Paint.Align.CENTER
    }
    private val infoPaint = Paint().apply {
        color = 0xFF888888.toInt()
        textSize = 14f
        isAntiAlias = true
        typeface = FontManager.getRegular()
        textAlign = Paint.Align.CENTER
    }
    private val dotPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }
    private val starPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
        color = 0xFF8899BB.toInt()
    }
    private var screenWidth = 0f
    private var screenHeight = 0f

    // Page 0: Weapons & Passives
    private val weaponRects = Array(12) { RectF() }
    private val passiveRects = Array(PassiveDefinitions.getAllPassives().size) { RectF() }

    // Page 1: Evolutions & Resets
    private val evolutionRects = Array(12) { RectF() }
    private var resetSmallRect = RectF()
    private var resetBigRect = RectF()
    private var dieRect = RectF()
    private var exportSaveRect = RectF()
    private var importSaveRect = RectF()

    // Page 3: Flak Designs (active designs: 35, 36, 38 — randomly selected at runtime)
    var debugFlakAge: Float = 0f
    private val flakCellRects = Array(3) { RectF() }
    private val flakActiveDesigns = intArrayOf(35, 36, 38)

    // Page 5: Black Market Designs
    private val BLACK_MARKET_PAGE = 5
    private var blackMarketScrollY = 0f
    private var blackMarketLastY = 0f
    private var debugStars: List<FloatArray>? = null   // [x, y, r] per star

    private fun drawDebugStarfield(canvas: Canvas) {
        val stars = debugStars ?: run {
            val rnd = java.util.Random(7)
            val list = ArrayList<FloatArray>(120)
            repeat(120) {
                list.add(floatArrayOf(
                    rnd.nextFloat() * screenWidth,
                    rnd.nextFloat() * screenHeight,
                    0.6f + rnd.nextFloat() * 1.6f
                ))
            }
            debugStars = list
            list
        }
        for (s in stars) canvas.drawCircle(s[0], s[1], s[2], starPaint)
    }

    // Page 2: Story Debug
    private var bossNowRect = RectF()
    private var setCorruptRect = RectF()
    private var killPilotRect = RectF()
    private var killAllRect = RectF()
    private var unlockCrystalRect = RectF()
    private var resetStoryRect = RectF()
    private var grantBandRect = RectF()
    private var clrBandRect = RectF()
    // Desert debug buttons
    private var playDesertRect = RectF()
    private var playDesertP2Rect = RectF()
    private var desertCrystalRect = RectF()
    private var astroLoopRect = RectF()
    private var setDesertFlagsRect = RectF()
    private var clrDesertRect = RectF()
    private var loopRect1 = RectF()
    private var loopRect2 = RectF()
    private var loopRect3 = RectF()

    // Page 6: Arcade (BELT RUN cabinet debug)
    private var arcadeOpenRect = RectF()
    private var arcadePlayRect = RectF()
    private var arcadeCreditsRect = RectF()
    private var arcadeClearPilotRect = RectF()
    private var arcadeClearAllRect = RectF()
    private var arcadeResetRect = RectF()
    // Index 0 is the authored opening; 1..5 are the five patterns.
    private val arcadePhaseRects = Array(6) { RectF() }
    // Same five patterns, landed on at lap 2 instead of lap 1 — the escalation was
    // otherwise reachable only by surviving a full 75-second lap first. Index i is
    // pattern i+1 (there is no lap-2 "OPEN").
    private val arcadeLap2PhaseRects = Array(5) { RectF() }

    private var closeButtonRect = RectF()

    var renderScale: Float = 1f

    /**
     * False when the menu is hosted by the hangar, where there is no live run.
     *
     * Pages 0 and 1 are the only ones that read run state — `renderWeaponsPassivesPage`,
     * `renderEvolutionsResetsPage` and `handleWeaponsPassivesTouch`. Everything else reads the
     * `debug*` persistence mirrors, which the hangar populates itself.
     *
     * Those two pages draw dimmed and inert rather than being hidden. Labelled, not hidden: it is
     * the treatment already used for the dimmed ARCADE buttons.
     */
    var runContext: Boolean = true

    // Swipe tracking
    private var swipeStartX = 0f
    private var swipeStartY = 0f
    private var isSwiping = false

    private val marginX = 16f
    private val buttonGap = 8f


    fun initialize(width: Float, height: Float) {
        screenWidth = width
        screenHeight = height
    }

    fun render(canvas: Canvas, state: GameState) {
        canvas.drawRect(0f, 0f, screenWidth, screenHeight, bgPaint)

        if (!runContext && (state.debugMenuPage == 0 || state.debugMenuPage == 1)) {
            drawUnavailablePage(canvas)
            drawPageDots(canvas, state.debugMenuPage)
            drawCloseButton(canvas)
            return
        }

        when (state.debugMenuPage) {
            0 -> renderWeaponsPassivesPage(canvas, state)
            1 -> renderEvolutionsResetsPage(canvas, state)
            2 -> renderPhase4Page(canvas, state)
            3 -> renderFlakDesignsPage(canvas, state)
            4 -> drawThrusterPage(canvas)
            5 -> renderBlackMarketPage(canvas, state)
            6 -> renderArcadePage(canvas, state)
        }

        drawPageDots(canvas, state.debugMenuPage)
        drawCloseButton(canvas)
    }

    /** The two run-only pages, shown from the hangar. Visible, named, and inert. */
    private fun drawUnavailablePage(canvas: Canvas) {
        var y = 60f
        canvas.drawText("NOT AVAILABLE HERE", screenWidth / 2f, y, titlePaint)
        y += 90f
        canvas.drawText("Weapons, passives and evolutions", screenWidth / 2f, y, infoPaint)
        y += 44f
        canvas.drawText("need a live run. Launch, then use", screenWidth / 2f, y, infoPaint)
        y += 44f
        canvas.drawText("the button from inside the game.", screenWidth / 2f, y, infoPaint)
    }

    // =======================================================================
    // Page 0: Weapons & Passives
    // =======================================================================

    private fun renderWeaponsPassivesPage(canvas: Canvas, state: GameState) {
        var y = 60f

        canvas.drawText("WEAPONS & PASSIVES", screenWidth / 2f, y, titlePaint)
        y += 40f

        val sectionCols = 3
        val sectionRows = 4
        val gridWidth = screenWidth - marginX * 2
        val sectionHeight = (screenHeight - y - 140f) / 2f
        val buttonWidth = (gridWidth - (sectionCols - 1) * buttonGap) / sectionCols
        val buttonHeight = (sectionHeight - (sectionRows - 1) * buttonGap - 24f) / sectionRows

        infoPaint.color = 0xFF888888.toInt()
        canvas.drawText("WEAPONS", screenWidth / 2f, y, infoPaint)
        y += 20f

        val baseWeapons = WeaponDefinitions.getBaseWeapons()
        for (i in baseWeapons.indices) {
            val row = i / sectionCols
            val col = i % sectionCols
            val bx = marginX + col * (buttonWidth + buttonGap)
            val by = y + row * (buttonHeight + buttonGap)
            weaponRects[i] = RectF(bx, by, bx + buttonWidth, by + buttonHeight)

            val level = state.getWeaponLevel(baseWeapons[i].id)
            val hasIt = level > 0

            btnFillPaint.color = if (hasIt) 0xFF224488.toInt() else 0xFF222222.toInt()
            canvas.drawRoundRect(weaponRects[i], 6f, 6f, btnFillPaint)

            btnStrokePaint.color = if (hasIt) 0xFF4488FF.toInt() else 0xFF444444.toInt()
            canvas.drawRoundRect(weaponRects[i], 6f, 6f, btnStrokePaint)

            btnTextPaint.color = if (hasIt) 0xFFFFFFFF.toInt() else 0xFF777777.toInt()
            btnTextPaint.textSize = 11f
            canvas.drawText(baseWeapons[i].name, bx + buttonWidth / 2f, by + buttonHeight * 0.45f, btnTextPaint)

            btnNumPaint.color = if (hasIt) 0xFF88BBFF.toInt() else 0xFF555555.toInt()
            canvas.drawText("L$level", bx + buttonWidth / 2f, by + buttonHeight * 0.80f, btnNumPaint)
        }
        btnTextPaint.textSize = 13f

        y += sectionHeight + 10f
        infoPaint.color = 0xFF888888.toInt()
        canvas.drawText("PASSIVES", screenWidth / 2f, y, infoPaint)
        y += 20f

        val passives = PassiveDefinitions.getAllPassives()
        for (i in passives.indices) {
            val row = i / sectionCols
            val col = i % sectionCols
            val bx = marginX + col * (buttonWidth + buttonGap)
            val by = y + row * (buttonHeight + buttonGap)
            passiveRects[i] = RectF(bx, by, bx + buttonWidth, by + buttonHeight)

            val stacks = state.getPassiveStacks(passives[i].id)
            val hasIt = stacks > 0

            btnFillPaint.color = if (hasIt) 0xFF226633.toInt() else 0xFF222222.toInt()
            canvas.drawRoundRect(passiveRects[i], 6f, 6f, btnFillPaint)

            btnStrokePaint.color = if (hasIt) 0xFF44CC66.toInt() else 0xFF444444.toInt()
            canvas.drawRoundRect(passiveRects[i], 6f, 6f, btnStrokePaint)

            btnTextPaint.color = if (hasIt) 0xFFFFFFFF.toInt() else 0xFF777777.toInt()
            btnTextPaint.textSize = 11f
            canvas.drawText(passives[i].name, bx + buttonWidth / 2f, by + buttonHeight * 0.45f, btnTextPaint)

            btnNumPaint.color = if (hasIt) 0xFF88FFaa.toInt() else 0xFF555555.toInt()
            canvas.drawText("x$stacks", bx + buttonWidth / 2f, by + buttonHeight * 0.80f, btnNumPaint)
        }
        btnTextPaint.textSize = 13f
    }

    // =======================================================================
    // Page 1: Evolutions & Resets
    // =======================================================================

    private fun renderEvolutionsResetsPage(canvas: Canvas, state: GameState) {
        var y = 60f

        canvas.drawText("EVOLUTIONS & RESETS", screenWidth / 2f, y, titlePaint)
        y += 40f

        val sectionCols = 3
        val sectionRows = 4
        val gridWidth = screenWidth - marginX * 2
        val buttonWidth = (gridWidth - (sectionCols - 1) * buttonGap) / sectionCols
        val evoSectionHeight = screenHeight * 0.55f
        val buttonHeight = (evoSectionHeight - (sectionRows - 1) * buttonGap - 24f) / sectionRows

        infoPaint.color = 0xFF888888.toInt()
        canvas.drawText("EVOLUTIONS", screenWidth / 2f, y, infoPaint)
        y += 20f

        val baseWeapons = WeaponDefinitions.getBaseWeapons()
        for (i in baseWeapons.indices) {
            val weapon = baseWeapons[i]
            val evolvedId = weapon.evolutionWeaponId ?: continue
            val evolvedDef = WeaponDefinitions.getWeaponDef(evolvedId)

            val row = i / sectionCols
            val col = i % sectionCols
            val bx = marginX + col * (buttonWidth + buttonGap)
            val by = y + row * (buttonHeight + buttonGap)
            evolutionRects[i] = RectF(bx, by, bx + buttonWidth, by + buttonHeight)

            val hasIt = state.hasEvolution(evolvedId)

            btnFillPaint.color = if (hasIt) 0xFF664400.toInt() else 0xFF222222.toInt()
            canvas.drawRoundRect(evolutionRects[i], 6f, 6f, btnFillPaint)

            btnStrokePaint.color = if (hasIt) 0xFFFF8800.toInt() else 0xFF444444.toInt()
            canvas.drawRoundRect(evolutionRects[i], 6f, 6f, btnStrokePaint)

            val name = evolvedDef?.name ?: evolvedId
            btnTextPaint.color = if (hasIt) 0xFFFFFFFF.toInt() else 0xFF777777.toInt()
            btnTextPaint.textSize = 11f
            canvas.drawText(name, bx + buttonWidth / 2f, by + buttonHeight * 0.40f, btnTextPaint)

            infoPaint.color = if (hasIt) 0xFFFFCC88.toInt() else 0xFF555555.toInt()
            canvas.drawText(weapon.name, bx + buttonWidth / 2f, by + buttonHeight * 0.72f, infoPaint)
        }
        btnTextPaint.textSize = 13f

        y += evoSectionHeight + 20f

        val resetBtnWidth = screenWidth * 0.28f
        val resetBtnHeight = 60f
        val gap = 12f
        val totalResetWidth = resetBtnWidth * 3 + gap * 2
        val startX = (screenWidth - totalResetWidth) / 2f

        resetSmallRect = RectF(startX, y, startX + resetBtnWidth, y + resetBtnHeight)
        btnFillPaint.color = 0xFF442222.toInt()
        canvas.drawRoundRect(resetSmallRect, 8f, 8f, btnFillPaint)
        btnStrokePaint.color = 0xFFAA4444.toInt()
        canvas.drawRoundRect(resetSmallRect, 8f, 8f, btnStrokePaint)
        closeTextPaint.color = 0xFFFFAAAA.toInt()
        closeTextPaint.textSize = 16f
        canvas.drawText("RESET + \u00A5100", resetSmallRect.centerX(), resetSmallRect.centerY() + 6f, closeTextPaint)

        val bigX = startX + resetBtnWidth + gap
        resetBigRect = RectF(bigX, y, bigX + resetBtnWidth, y + resetBtnHeight)
        btnFillPaint.color = 0xFF224422.toInt()
        canvas.drawRoundRect(resetBigRect, 8f, 8f, btnFillPaint)
        btnStrokePaint.color = 0xFF44AA44.toInt()
        canvas.drawRoundRect(resetBigRect, 8f, 8f, btnStrokePaint)
        closeTextPaint.color = 0xFFAAFFAA.toInt()
        canvas.drawText("RICH RESET", resetBigRect.centerX(), resetBigRect.centerY() + 6f, closeTextPaint)

        val dieX = bigX + resetBtnWidth + gap
        dieRect = RectF(dieX, y, dieX + resetBtnWidth, y + resetBtnHeight)
        btnFillPaint.color = 0xFF441111.toInt()
        canvas.drawRoundRect(dieRect, 8f, 8f, btnFillPaint)
        btnStrokePaint.color = 0xFFFF2222.toInt()
        canvas.drawRoundRect(dieRect, 8f, 8f, btnStrokePaint)
        closeTextPaint.color = 0xFFFF4444.toInt()
        canvas.drawText("DIE", dieRect.centerX(), dieRect.centerY() + 6f, closeTextPaint)

        closeTextPaint.color = 0xFFCCCCCC.toInt()
        closeTextPaint.textSize = 20f
    }

    // =======================================================================
    // Page 2: Story Debug
    // =======================================================================

    private fun renderPhase4Page(canvas: Canvas, state: GameState) {
        var y = 60f

        canvas.drawText("STORY DEBUG", screenWidth / 2f, y, titlePaint)
        y += 24f

        infoPaint.color = 0xFF888888.toInt()
        val phaseName = when (state.debugStoryPhase) { 0 -> "NORMAL"; 1 -> "CORRUPT"; 2 -> "ASTRO"; else -> "?" }
        canvas.drawText("Stage: $phaseName | Dead: ${state.debugDeadPilotCount}/11 | Crystal: ${if (state.debugCrystalUnlocked) "Y" else "N"}", screenWidth / 2f, y, infoPaint)
        y += 16f
        canvas.drawText("Loop: ${state.debugStoryLoop}", screenWidth / 2f, y, infoPaint)
        y += 14f
        // Desert info line
        val desertStatus = when {
            state.debugDesertGoodEnding -> "good"
            state.debugDesertCompleted -> "done"
            else -> "none"
        }
        canvas.drawText("Desert:$desertStatus", screenWidth / 2f, y, infoPaint)
        y += 24f

        val btnWidth = screenWidth * 0.42f
        val btnHeight = 42f
        val gap = 8f
        val leftX = (screenWidth - btnWidth * 2 - gap) / 2f
        val rightX = leftX + btnWidth + gap

        // Row 1: BOSS NOW + SET CORRUPT
        bossNowRect = RectF(leftX, y, leftX + btnWidth, y + btnHeight)
        if (runContext) {
            drawPhase4Button(canvas, bossNowRect, "BOSS NOW", "Skip to 9:59",
                0xFF442244.toInt(), 0xFFAA44AA.toInt())
        } else {
            drawPhase4Button(canvas, bossNowRect, "BOSS NOW", "Needs a run",
                0xFF1a1a1a.toInt(), 0xFF333333.toInt())
        }

        setCorruptRect = RectF(rightX, y, rightX + btnWidth, y + btnHeight)
        drawPhase4Button(canvas, setCorruptRect, "SET CORRUPT", "storyPhase = 1", 0xFF442222.toInt(), 0xFFAA2222.toInt())

        y += btnHeight + gap

        // Row 3: KILL PILOT + KILL ALL
        killPilotRect = RectF(leftX, y, leftX + btnWidth, y + btnHeight)
        drawPhase4Button(canvas, killPilotRect, "KILL PILOT", "Next alive pilot", 0xFF443322.toInt(), 0xFFAA6644.toInt())

        killAllRect = RectF(rightX, y, rightX + btnWidth, y + btnHeight)
        drawPhase4Button(canvas, killAllRect, "KILL ALL", "All 11 pilots", 0xFF442211.toInt(), 0xFFAA4422.toInt())

        y += btnHeight + gap

        // Row 4: BUY CRYSTAL + RESET STORY
        unlockCrystalRect = RectF(leftX, y, leftX + btnWidth, y + btnHeight)
        drawPhase4Button(canvas, unlockCrystalRect, "BUY CRYSTAL", "Unlock + purchase", 0xFF224444.toInt(), 0xFF44AAAA.toInt())

        resetStoryRect = RectF(rightX, y, rightX + btnWidth, y + btnHeight)
        drawPhase4Button(canvas, resetStoryRect, "RESET STORY", "Clear all story", 0xFF224422.toInt(), 0xFF44AA44.toInt())

        y += btnHeight + gap

        // Row 5: CLR DESERT
        clrDesertRect = RectF(rightX, y, rightX + btnWidth, y + btnHeight)
        drawPhase4Button(canvas, clrDesertRect, "CLR DESERT", "Clear all desert", 0xFF442222.toInt(), 0xFFAA4444.toInt())

        y += btnHeight + gap

        // Row 6: GRANT BAND + CLR BAND
        grantBandRect = RectF(leftX, y, leftX + btnWidth, y + btnHeight)
        drawPhase4Button(canvas, grantBandRect, "GRANT BAND", "All 12 bandanas", 0xFF223344.toInt(), 0xFF4488CC.toInt())

        clrBandRect = RectF(rightX, y, rightX + btnWidth, y + btnHeight)
        drawPhase4Button(canvas, clrBandRect, "CLR BAND", "Clear bandanas", 0xFF332222.toInt(), 0xFFCC6666.toInt())

        y += btnHeight + gap

        // --- Desert section ---
        infoPaint.color = 0xFFAA8844.toInt()
        canvas.drawText("DESERT", screenWidth / 2f, y + 10f, infoPaint)
        y += 18f

        // Row 6: DESERT + DESERT P2
        playDesertRect = RectF(leftX, y, leftX + btnWidth, y + btnHeight)
        if (runContext) {
            drawPhase4Button(canvas, playDesertRect, "DESERT", "Start phase 0",
                0xFF443311.toInt(), 0xFFAA8833.toInt())
        } else {
            drawPhase4Button(canvas, playDesertRect, "DESERT", "Needs a run",
                0xFF1a1a1a.toInt(), 0xFF333333.toInt())
        }

        playDesertP2Rect = RectF(rightX, y, rightX + btnWidth, y + btnHeight)
        if (runContext) {
            drawPhase4Button(canvas, playDesertP2Rect, "DESERT P2", "Escalation",
                0xFF443311.toInt(), 0xFFAA6622.toInt())
        } else {
