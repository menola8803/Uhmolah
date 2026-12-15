package se.snc.uhmolah.call;

import android.telephony.PhoneStateListener;
import android.telephony.PreciseCallState;

import java.util.concurrent.Executor;

/**
 * Exakt samtalsläge (kräver READ_PRECISE_PHONE_STATE, som Uhmolah får som systemapp via rotmodulen).
 * Visar när ett utgående samtal går från "ringer upp" till "pågår", så att timern startar när motparten svarar.
 * onPreciseCallStateChanged är en dold metod i PhoneStateListener; den här klassen ersätter den.
 */
@SuppressWarnings("deprecation")
public class PreciseCallWatcher extends PhoneStateListener {
    /** Androids PhoneStateListener.LISTEN_PRECISE_CALL_STATE (dold konstant). */
    public static final int LISTEN_PRECISE_CALL_STATE = 0x00000800;
    public static final int STATE_ACTIVE = 1;
    public static final int STATE_DIALING = 3;
    public static final int STATE_ALERTING = 4;

    public interface Callback { void onForegroundState(int state); }

    private final Callback callback;

    public PreciseCallWatcher(Executor executor, Callback callback) {
        super(executor);
        this.callback = callback;
    }

    public void onPreciseCallStateChanged(PreciseCallState state) {
        try { callback.onForegroundState(state.getForegroundCallState()); } catch (Throwable ignored) { }
    }
}
