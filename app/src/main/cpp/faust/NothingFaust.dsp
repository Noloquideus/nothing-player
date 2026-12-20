declare name "Nothing Faust DSP";
declare version "2.0";

import("stdfaust.lib");

maxBands = 16;
preampDb = hslider("preamp", 0.0, -12.0, 6.0, 0.01);
limiterOn = checkbox("limiter");
bassBoostDb = hslider("bass", 0.0, 0.0, 12.0, 0.01);
loudnessOn = checkbox("loudness");
dynamicBassOn = checkbox("dynamic_bass");
clarityOn = checkbox("clarity");
compressorOn = checkbox("compressor");
compressorThreshold = hslider("compressor_threshold", -18.0, -60.0, 0.0, 0.1);
compressorRatio = hslider("compressor_ratio", 2.0, 1.0, 20.0, 0.1);
stereoWidth = hslider("stereo_width", 1.0, 0.0, 2.0, 0.01);

bandFreq(i) = hslider("freq_%i", 1000.0, 20.0, 20000.0, 0.1);
bandGain(i) = hslider("gain_%i", 0.0, -12.0, 12.0, 0.01);
bandQ(i) = hslider("q_%i", 1.0, 0.1, 10.0, 0.01);
bandType(i) = nentry("type_%i", 0, 0, 5, 1);
bandOn(i) = checkbox("band_%i");

safeFreq(f) = max(20.0, min(f, ma.SR * 0.45));
peak(f, g, q) = fi.peak_eq(g, safeFreq(f), max(safeFreq(f) / max(q, 0.1), 1.0));
lowShelf(f, g, q) = fi.lowshelf(2, g, safeFreq(f)) : fi.peak_eq(0.0, safeFreq(f), max(safeFreq(f) / max(q, 0.1), 1.0));
highShelf(f, g, q) = fi.highshelf(2, g, safeFreq(f)) : fi.peak_eq(0.0, safeFreq(f), max(safeFreq(f) / max(q, 0.1), 1.0));
lowPass(f, q) = fi.resonlp(safeFreq(f), max(q, 0.1), 1.0);
highPass(f, q) = fi.resonhp(safeFreq(f), max(q, 0.1), 1.0);
notch(f, q) = fi.peak_eq(-24.0, safeFreq(f), max(safeFreq(f) / max(q, 0.1), 1.0));

bandFilter(i) = _ <: (
    peak(bandFreq(i), bandGain(i), bandQ(i)),
    lowShelf(bandFreq(i), bandGain(i), bandQ(i)),
    highShelf(bandFreq(i), bandGain(i), bandQ(i)),
    lowPass(bandFreq(i), bandQ(i)),
    highPass(bandFreq(i), bandQ(i)),
    notch(bandFreq(i), bandQ(i))
) : ba.selectn(6, int(bandType(i))) : ba.bypass1(1.0 - bandOn(i), _);

eqChain = seq(i, maxBands, bandFilter(i));
bassStage = ba.bypass1(bassBoostDb < 0.001, fi.low_shelf(bassBoostDb, 100.0));
loudnessStage = ba.bypass1(1.0 - loudnessOn, fi.low_shelf(2.5, 90.0) : fi.high_shelf(2.0, 9000.0));
clarityStage = ba.bypass1(1.0 - clarityOn, fi.peak_eq(2.5, 3500.0, 3500.0));
dynamicBassStage = _ <: _, fi.lowpass(1, 120.0) : *(1.0), abs : _, si.smooth(ba.tau2pole(0.05)) : lift
with {
    lift(x, env) = x * (1.0 + dynamicBassOn * max(0.0, 0.18 - env) * 2.0);
};

stereoStage(l, r) = mid + side, mid - side
with {
    mid = (l + r) * 0.5;
    side = (l - r) * 0.5 * stereoWidth;
};

channelChain = eqChain : bassStage : loudnessStage : clarityStage : dynamicBassStage;
compStage = ba.bypass2(1.0 - compressorOn, co.compressor_stereo(compressorRatio, compressorThreshold, 0.02, 0.15));
ceiling = 0.891250938;
hardCeiling = max(-ceiling), max(-ceiling) : min(ceiling), min(ceiling);
limitStage = ba.bypass2(1.0 - limiterOn, co.limiter_lad_N(2, 0.004, ceiling, 0.001, 0.004, 0.1)) : hardCeiling;

process = stereoStage
    : *(ba.db2linear(preampDb)), *(ba.db2linear(preampDb))
    : channelChain, channelChain
    : compStage
    : limitStage;
