declare name "Nothing Faust DSP";
declare version "1.0";

import("stdfaust.lib");

preampDb = hslider("preamp", 0.0, -12.0, 6.0, 0.01);
limiterOn = checkbox("limiter");
gain = ba.db2linear(preampDb);
softLimit(x) = select2(limiterOn, x, ma.tanh(x * 1.2) / ma.tanh(1.2));

process = _,_ : *(gain), *(gain) : softLimit, softLimit;
