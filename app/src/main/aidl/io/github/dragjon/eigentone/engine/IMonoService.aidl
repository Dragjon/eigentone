package io.github.dragjon.eigentone.engine;

/** Runs in Shizuku's process as the shell, which is allowed to change Android's Mono audio. */
interface IMonoService {
    /** Shizuku calls this code to end the process. */
    void destroy() = 16777114;

    /** Turns Android's Mono audio on or off. Returns the settings command's exit code, 0 when it worked. */
    int setMono(boolean on) = 1;

    /** Blends left and right, from 0, off, to 1, the same in both. Returns null when it runs, or the problem. */
    String setBlend(float amount) = 2;
    int setBalance(float balance) = 3;
    String setUp() = 4;
    String players() = 5;

    /** Widens the sound, from 0, as recorded, to 1, the widest. Returns null when it runs, or the problem. */
    String setWidth(float amount) = 7;

    /** Feeds each channel's lows to the other ear, from 0, off, to 1. Returns null when it runs, or the problem. */
    String setCrossfeed(float amount) = 8;

    /** The music volume as Android holds it, as one line, or null if it couldn't be read. */
    String volume() = 9;

    /** Keeps the stage running for reverb. Returns "ok <session>" or "error <problem>". */
    String setReverb(boolean on) = 10;

    /** The Bluetooth codec playing now, as the helper's line. */
    String codec() = 11;

    /** Asks for a Bluetooth codec on the headphones playing now. */
    String setCodec(int type, long specific1) = 12;

    /** Sets apps' volumes, as `package=gain` pairs. Returns how many players it set. */
    int setAppVolumes(String spec) = 13;

    /** How loud each app playing is, as `package=dB` pairs. [stop] lets the meters go. */
    String levels(boolean stop) = 14;

    /** Convolves media with the impulse response saved at [path], [mix] from 0 to 1. Null when it runs, or the problem. */
    String setStudio(String path, float mix) = 15;
    String setSkipped(String uids, boolean games) = 16;

    /** Keeps a running stage going with nothing to do, through Bypass. Null when it worked, or the problem. */
    String setHold(boolean on) = 17;

    /** Stops the stage at once, with all it was doing, as it moves into Eigentone. */
    void stopStage() = 18;
}
