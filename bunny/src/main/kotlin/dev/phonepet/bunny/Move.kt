package dev.phonepet.bunny

/**
 * Everything the pet can do. The movements themselves are in IdleMoves.kt and TouchMoves.kt.
 *
 * [run] is called every tick with the seconds since the movement began.
 * It returns false when the movement is finished.
 */
enum class Move(internal val run: Bunny.(t: Double) -> Boolean) {
    BINKY(Bunny::binky),
    HOP(Bunny::hop),
    LOOK(Bunny::look),
    EAR_FLICK(Bunny::earFlick),
    GROOM(Bunny::groom),
    THUMP(Bunny::thump),
    WAVE(Bunny::wave),
    YAWN(Bunny::yawn),
    NOD(Bunny::nod),
    SNEEZE(Bunny::sneeze),
    SHIVER(Bunny::shiver),
    PEEK(Bunny::peek),
    SIGH(Bunny::sigh),
    STIR(Bunny::stir),
    DREAM(Bunny::dream),

    BOOP(Bunny::boop),
    FLINCH(Bunny::flinch),
    GIGGLE(Bunny::giggle),
    FOOT(Bunny::ticklishFoot),
    HUFF(Bunny::huff),
    MUNCH(Bunny::munch);

    companion object {
        private val HEALTHY = arrayOf(LOOK, EAR_FLICK, GROOM, HOP, BINKY, THUMP, WAVE)
        private val TIRED = arrayOf(YAWN, NOD, NOD, EAR_FLICK)
        private val SICK = arrayOf(SNEEZE, SHIVER, LOOK)
        private val VERY_SICK = arrayOf(SIGH, PEEK)
        private val SLEEPING = arrayOf(DREAM, STIR)

        /** What the pet picks from by itself when nobody touches it. */
        internal fun idle(mood: Mood) = when (mood) {
            Mood.HEALTHY -> HEALTHY
            Mood.TIRED -> TIRED
            Mood.SICK -> SICK
            Mood.VERY_SICK -> VERY_SICK
            Mood.SLEEPING -> SLEEPING
        }
    }
}
