package com.pixelbeat.player

import android.graphics.Color

data class SpriteFrameStep(
    val frameIndex: Int,
    val durationMs: Long
)

data class PixelSprite(
    val name: String,
    val frames: List<Array<String>>,
    val timeline: List<SpriteFrameStep>,
    val backgroundColor: Int = PixelArtSprites.DEFAULT_UNLIT_COLOR
)

object PixelArtSprites {

    const val GRID_SIZE = 24
    val DEFAULT_UNLIT_COLOR: Int = Color.parseColor("#181A22")
    val WHITE_BG_COLOR: Int = Color.parseColor("#F1F5F9")

    fun colorForSymbol(symbol: Char): Int? = when (symbol) {
        '.' -> null
        'R' -> Color.parseColor("#EF233C") // Spider-Man & Miles crimson red
        'K' -> Color.parseColor("#08090C") // Brand New Day black webbing & eye rims
        'W' -> Color.parseColor("#FFFFFF") // Bright white lenses & Gwen mask
        'S' -> Color.parseColor("#94A3B8") // Gwen hood shadow
        'M' -> Color.parseColor("#EC4899") // Gwen magenta inner hood
        'C' -> Color.parseColor("#22D3EE") // Gwen cyan accent
        'E' -> Color.parseColor("#FFFFFF") // Gwen pure white eyes
        'B' -> Color.parseColor("#12141C") // Miles deep black mask
        'N' -> Color.parseColor("#0A0B10") // Miles lower mask shadow
        else -> null
    }

    // 1. Spider-Man (Brand New Day inspired: crisp black spider-web lines + bold black-rimmed eyes)
    private val SPIDERMAN_OPEN = arrayOf(
        "........................",
        ".......RRRRRRRRRR.......",
        ".....RRRKRRRRRRKRRR.....",
        "....RRRRRKRRRRKRRRRR....",
        "...RRKKKKKKKKKKKKKKRR...",
        "...RRRRRRKRRRRKRRRRRR...",
        "..RRRRRRRRKRRKRRRRRRRR..",
        "..RRKKKRRRRKKRRRRKKKRR..",
        "..RKWWWKKRRKKRRKKWWWKR..",
        "..RKWWWWWKRRRRKWWWWWKR..",
        "..RKWWWWWWKRRKWWWWWWKR..",
        "..RKWWWWWWKKKKWWWWWWKR..",
        "..RKKWWWWKRRRRKWWWWKKR..",
        "..RRKKWWWKRRRRKWWWKKRR..",
        "...RRKKKKRRKKRRKKKKRR...",
        "...RRRRRRKRRRRKRRRRRR...",
        "....RRRRKRRRRRRKRRRR....",
        "....RRKKKKKKKKKKKKRR....",
        ".....RRKRRRRRRRRKRR.....",
        "......RKRRRRRRRRKR......",
        ".......RRRRKKRRRR.......",
        ".........RRRRRR.........",
        "........................",
        "........................"
    )

    private val SPIDERMAN_HALF = arrayOf(
        "........................",
        ".......RRRRRRRRRR.......",
        ".....RRRKRRRRRRKRRR.....",
        "....RRRRRKRRRRKRRRRR....",
        "...RRKKKKKKKKKKKKKKRR...",
        "...RRRRRRKRRRRKRRRRRR...",
        "..RRRRRRRRKRRKRRRRRRRR..",
        "..RRRRRRRRRKKRRRRRRRRR..",
        "..RRRRRRRRRKKRRRRRRRRR..",
        "..RKKKKKKRRRRRRKKKKKKR..",
        "..RKKWWWWWKRRKWWWWWKKR..",
        "..RRKKWWWWKKKKWWWWKKRR..",
        "..RRRKKKKKRRRRKKKKKRRR..",
        "..RRRRRRRRRRRRRRRRRRRR..",
        "...RRRRRRRRKKRRRRRRRR...",
        "...RRRRRRKRRRRKRRRRRR...",
        "....RRRRKRRRRRRKRRRR....",
        "....RRKKKKKKKKKKKKRR....",
        ".....RRKRRRRRRRRKRR.....",
        "......RKRRRRRRRRKR......",
        ".......RRRRKKRRRR.......",
        ".........RRRRRR.........",
        "........................",
        "........................"
    )

    private val SPIDERMAN_CLOSED = arrayOf(
        "........................",
        ".......RRRRRRRRRR.......",
        ".....RRRKRRRRRRKRRR.....",
        "....RRRRRKRRRRKRRRRR....",
        "...RRKKKKKKKKKKKKKKRR...",
        "...RRRRRRKRRRRKRRRRRR...",
        "..RRRRRRRRKRRKRRRRRRRR..",
        "..RRRRRRRRRKKRRRRRRRRR..",
        "..RRRRRRRRRKKRRRRRRRRR..",
        "..RRRRRRRRRKKRRRRRRRRR..",
        "..RKKKKKRRRRRRRRKKKKKR..",
        "..RRRKKKKKRRRRKKKKKRRR..",
        "..RRRRRRRRRRRRRRRRRRRR..",
        "..RRRRRRRRRRRRRRRRRRRR..",
        "...RRRRRRRRKKRRRRRRRR...",
        "...RRRRRRKRRRRKRRRRRR...",
        "....RRRRKRRRRRRKRRRR....",
        "....RRKKKKKKKKKKKKRR....",
        ".....RRKRRRRRRRRKRR.....",
        "......RKRRRRRRRRKR......",
        ".......RRRRKKRRRR.......",
        ".........RRRRRR.........",
        "........................",
        "........................"
    )

    // 2. Gwen Stacy (Ghost-Spider) — 24x24
    private val GWEN_OPEN = arrayOf(
        "........WWWWWWWW........",
        "......WWWWWWWWWWWW......",
        "....WWWWSSWWWWSSWWWW....",
        "...WWWSMMMMMMMMMMSWWW...",
        "..WWSMMMWWWWWWWWMMMSWW..",
        "..WSMMWWWWWWWWWWWWMMSW..",
        ".WSMMWWWWWWWWWWWWWWMMSW.",
        ".WSMWWKKKWWWWWWKKKWWMSW.",
        ".WSMWKEEEKKWWKKEEEKWMSW.",
        ".WSMWKEEEEKWWKEEEEKWMSW.",
        ".WSMWKEEEEKWWKEEEEKWMSW.",
        ".WSMWKEEEEKWWKEEEEKWMSW.",
        ".WSMWWKEEEKWWKEEEKWWMSW.",
        ".WSMWWKKEEKWWKEEKKWWMSW.",
        "..WSMWWKKKKWWKKKKWWMSW..",
        "..WSSMWWWWWWWWWWWWMSSW..",
        "...WSMMWWWWWWWWWWMMSW...",
        "...WWSMMMWWWWWWMMMSWW...",
        "....WSSCCCCCCCCCCSSW....",
        ".....WWWWWWWWWWWWWW.....",
        "......WWSSWWWWSSWW......",
        ".......WWWWWWWWWW.......",
        "........................",
        "........................"
    )

    private val GWEN_HALF = arrayOf(
        "........WWWWWWWW........",
        "......WWWWWWWWWWWW......",
        "....WWWWSSWWWWSSWWWW....",
        "...WWWSMMMMMMMMMMSWWW...",
        "..WWSMMMWWWWWWWWMMMSWW..",
        "..WSMMWWWWWWWWWWWWMMSW..",
        ".WSMMWWWWWWWWWWWWWWMMSW.",
        ".WSMWWWWWWWWWWWWWWWWMSW.",
        ".WSMWWWWWWWWWWWWWWWWMSW.",
        ".WSMWKKKKKKWWKKKKKKWMSW.",
        ".WSMWWKEEEKWWKEEEKWWMSW.",
        ".WSMWWKKEEKWWKEEKKWWMSW.",
        ".WSMWWWKKKKWWKKKKWWWMSW.",
        ".WSMWWWWWWWWWWWWWWWWMSW.",
        "..WSMWWWWWWWWWWWWWWMSW..",
        "..WSSMWWWWWWWWWWWWMSSW..",
        "...WSMMWWWWWWWWWWMMSW...",
        "...WWSMMMWWWWWWMMMSWW...",
        "....WSSCCCCCCCCCCSSW....",
        ".....WWWWWWWWWWWWWW.....",
        "......WWSSWWWWSSWW......",
        ".......WWWWWWWWWW.......",
        "........................",
        "........................"
    )

    private val GWEN_CLOSED = arrayOf(
        "........WWWWWWWW........",
        "......WWWWWWWWWWWW......",
        "....WWWWSSWWWWSSWWWW....",
        "...WWWSMMMMMMMMMMSWWW...",
        "..WWSMMMWWWWWWWWMMMSWW..",
        "..WSMMWWWWWWWWWWWWMMSW..",
        ".WSMMWWWWWWWWWWWWWWMMSW.",
        ".WSMWWWWWWWWWWWWWWWWMSW.",
        ".WSMWWWWWWWWWWWWWWWWMSW.",
        ".WSMWWWWWWWWWWWWWWWWMSW.",
        ".WSMWKKKKKWWWWKKKKKWMSW.",
        ".WSMWWWKKKKWWKKKKWWWMSW.",
        ".WSMWWWWWWWWWWWWWWWWMSW.",
        ".WSMWWWWWWWWWWWWWWWWMSW.",
        "..WSMWWWWWWWWWWWWWWMSW..",
        "..WSSMWWWWWWWWWWWWMSSW..",
        "...WSMMWWWWWWWWWWMMSW...",
        "...WWSMMMWWWWWWMMMSWW...",
        "....WSSCCCCCCCCCCSSW....",
        ".....WWWWWWWWWWWWWW.....",
        "......WWSSWWWWSSWW......",
        ".......WWWWWWWWWW.......",
        "........................",
        "........................"
    )

    // 3. Miles Morales (deep black mask + crimson webbing on bright white background) — 24x24
    private val MILES_OPEN = arrayOf(
        "........................",
        ".......BBBBBBBBBB.......",
        ".....BBBBBBRRBBBBBB.....",
        "....BBBBBRBBBBRBBBBB....",
        "...BBBBBRBBBBBBRBBBBB...",
        "...BBBRBBBBRRBBBBRBBB...",
        "..BBBBRBBBBBBBBBBRBBBB..",
        "..BBRRRBBBBRRBBBBRRRBB..",
        "..BRWWWRRBBRRBBRRWWWRB..",
        "..BRWWWWWRBBBBRWWWWWRB..",
        "..BRWWWWWWRBBRWWWWWWRB..",
        "..BRWWWWWWRBBRWWWWWWRB..",
        "..BRRWWWWRBBBBRWWWWRRB..",
        "..BBRRWWWRBBBBRWWWRRBB..",
        "...BBRRRRBBRRBBRRRRBB...",
        "...BBBBBBRBBBBRBBBBBB...",
        "....BBBBRBBBBBBRBBBB....",
        "....BBBRBBBBBBBBRBBB....",
        ".....NNNNNNNNNNNNNN.....",
        "......NNNNNRRNNNNN......",
        ".......NNNNNNNNNN.......",
        ".........NNNNNN.........",
        "........................",
        "........................"
    )

    private val MILES_HALF = arrayOf(
        "........................",
        ".......BBBBBBBBBB.......",
        ".....BBBBBBRRBBBBBB.....",
        "....BBBBBRBBBBRBBBBB....",
        "...BBBBBRBBBBBBRBBBBB...",
        "...BBBRBBBBRRBBBBRBBB...",
        "..BBBBRBBBBBBBBBBRBBBB..",
        "..BBBBBBBBBRRBBBBBBBBB..",
        "..BBBBBBBBBRRBBBBBBBBB..",
        "..BRRRRRRBBBBBBRRRRRRB..",
        "..BRRWWWWWRBBRWWWWWRRB..",
        "..BBRRWWWWRBBRWWWWRRBB..",
        "..BBBRRRRRBBBBRRRRRBBB..",
        "..BBBBBBBBBBBBBBBBBBBB..",
        "...BBBBBBBBRRBBBBBBBB...",
        "...BBBBBBRBBBBRBBBBBB...",
        "....BBBBRBBBBBBRBBBB....",
        "....BBBRBBBBBBBBRBBB....",
        ".....NNNNNNNNNNNNNN.....",
        "......NNNNNRRNNNNN......",
        ".......NNNNNNNNNN.......",
        ".........NNNNNN.........",
        "........................",
        "........................"
    )

    private val MILES_CLOSED = arrayOf(
        "........................",
        ".......BBBBBBBBBB.......",
        ".....BBBBBBRRBBBBBB.....",
        "....BBBBBRBBBBRBBBBB....",
        "...BBBBBRBBBBBBRBBBBB...",
        "...BBBRBBBBRRBBBBRBBB...",
        "..BBBBRBBBBBBBBBBRBBBB..",
        "..BBBBBBBBBRRBBBBBBBBB..",
        "..BBBBBBBBBRRBBBBBBBBB..",
        "..BBBBBBBBBRRBBBBBBBBB..",
        "..BRRRRRBBBBBBBBRRRRRB..",
        "..BBBRRRRRBBBBRRRRRBBB..",
        "..BBBBBBBBBBBBBBBBBBBB..",
        "..BBBBBBBBBBBBBBBBBBBB..",
        "...BBBBBBBBRRBBBBBBBB...",
        "...BBBBBBRBBBBRBBBBBB...",
        "....BBBBRBBBBBBRBBBB....",
        "....BBBRBBBBBBBBRBBB....",
        ".....NNNNNNNNNNNNNN.....",
        "......NNNNNRRNNNNN......",
        ".......NNNNNNNNNN.......",
        ".........NNNNNN.........",
        "........................",
        "........................"
    )

    private val SLOW_BLINK_TIMELINE = listOf(
        SpriteFrameStep(0, 1050L), // Eyes open
        SpriteFrameStep(1, 220L),  // Slowly closing
        SpriteFrameStep(2, 420L),  // Eyes closed
        SpriteFrameStep(1, 220L),  // Slowly opening
        SpriteFrameStep(0, 1090L)  // Eyes open
    )

    val ALL: List<PixelSprite> = listOf(
        PixelSprite(
            name = "Spider-Man",
            frames = listOf(SPIDERMAN_OPEN, SPIDERMAN_HALF, SPIDERMAN_CLOSED),
            timeline = SLOW_BLINK_TIMELINE,
            backgroundColor = DEFAULT_UNLIT_COLOR
        ),
        PixelSprite(
            name = "Gwen Stacy",
            frames = listOf(GWEN_OPEN, GWEN_HALF, GWEN_CLOSED),
            timeline = SLOW_BLINK_TIMELINE,
            backgroundColor = DEFAULT_UNLIT_COLOR
        ),
        PixelSprite(
            name = "Miles Morales",
            frames = listOf(MILES_OPEN, MILES_HALF, MILES_CLOSED),
            timeline = SLOW_BLINK_TIMELINE,
            backgroundColor = WHITE_BG_COLOR
        )
    )
}
