/* ------------------------------------------------------------
name: "Nothing Faust DSP"
version: "2.0"
Code generated with Faust 2.95.5 (https://faust.grame.fr)
Compilation options: -lang cpp -fpga-mem-th 4 -ct 1 -cn NothingFaustDsp -es 1 -mcd 16 -mdd 1024 -mdy 33 -single -ftz 0
------------------------------------------------------------ */

#ifndef  __NothingFaustDsp_H__
#define  __NothingFaustDsp_H__

#ifndef FAUSTFLOAT
#define FAUSTFLOAT float
#endif 

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <math.h>
#ifndef FAUST_INT_WRAP
#define FAUST_INT_WRAP
inline int faust_wrap_add(int a, int b) { return int((unsigned int)a + (unsigned int)b); }
inline int faust_wrap_sub(int a, int b) { return int((unsigned int)a - (unsigned int)b); }
inline int faust_wrap_mul(int a, int b) { return int((unsigned int)a * (unsigned int)b); }
#endif


#ifndef FAUSTCLASS 
#define FAUSTCLASS NothingFaustDsp
#endif

#ifdef __APPLE__ 
#define exp10f __exp10f
#define exp10 __exp10
#endif

#if defined(_WIN32)
#define RESTRICT __restrict
#else
#define RESTRICT __restrict__
#endif

static float NothingFaustDsp_faustpower2_f(float value_f) {
	return value_f * value_f;
}

class NothingFaustDsp : public dsp {
	
 private:
	
	FAUSTFLOAT fCheckbox0;
	FAUSTFLOAT fCheckbox1;
	FAUSTFLOAT fCheckbox2;
	int fSampleRate;
	float fConst0;
	float fConst1;
	float fConst2;
	float fConst3;
	float fConst4;
	float fConst5;
	float fConst6;
	FAUSTFLOAT fCheckbox3;
	float fConst7;
	float fConst8;
	float fConst9;
	float fConst10;
	float fConst11;
	float fConst12;
	float fConst13;
	float fConst14;
	float fConst15;
	float fConst16;
	float fConst17;
	float fConst18;
	float fConst19;
	FAUSTFLOAT fHslider0;
	float fConst20;
	float fConst21;
	float fConst22;
	float fConst23;
	float fConst24;
	float fConst25;
	FAUSTFLOAT fCheckbox4;
	FAUSTFLOAT fEntry0;
	float fConst26;
	FAUSTFLOAT fHslider1;
	float fConst27;
	FAUSTFLOAT fHslider2;
	float fConst28;
	FAUSTFLOAT fHslider3;
	FAUSTFLOAT fCheckbox5;
	FAUSTFLOAT fEntry1;
	FAUSTFLOAT fHslider4;
	FAUSTFLOAT fHslider5;
	FAUSTFLOAT fHslider6;
	FAUSTFLOAT fCheckbox6;
	FAUSTFLOAT fEntry2;
	FAUSTFLOAT fHslider7;
	FAUSTFLOAT fHslider8;
	FAUSTFLOAT fHslider9;
	FAUSTFLOAT fCheckbox7;
	FAUSTFLOAT fEntry3;
	FAUSTFLOAT fHslider10;
	FAUSTFLOAT fHslider11;
	FAUSTFLOAT fHslider12;
	FAUSTFLOAT fCheckbox8;
	FAUSTFLOAT fEntry4;
	FAUSTFLOAT fHslider13;
	FAUSTFLOAT fHslider14;
	FAUSTFLOAT fHslider15;
	FAUSTFLOAT fCheckbox9;
	FAUSTFLOAT fEntry5;
	FAUSTFLOAT fHslider16;
	FAUSTFLOAT fHslider17;
	FAUSTFLOAT fHslider18;
	FAUSTFLOAT fCheckbox10;
	FAUSTFLOAT fEntry6;
	FAUSTFLOAT fHslider19;
	FAUSTFLOAT fHslider20;
	FAUSTFLOAT fHslider21;
	FAUSTFLOAT fCheckbox11;
	FAUSTFLOAT fEntry7;
	FAUSTFLOAT fHslider22;
	FAUSTFLOAT fHslider23;
	FAUSTFLOAT fHslider24;
	FAUSTFLOAT fCheckbox12;
	FAUSTFLOAT fEntry8;
	FAUSTFLOAT fHslider25;
	FAUSTFLOAT fHslider26;
	FAUSTFLOAT fHslider27;
	FAUSTFLOAT fCheckbox13;
	FAUSTFLOAT fEntry9;
	FAUSTFLOAT fHslider28;
	FAUSTFLOAT fHslider29;
	FAUSTFLOAT fHslider30;
	FAUSTFLOAT fCheckbox14;
	FAUSTFLOAT fEntry10;
	FAUSTFLOAT fHslider31;
	FAUSTFLOAT fHslider32;
	FAUSTFLOAT fHslider33;
	FAUSTFLOAT fCheckbox15;
	FAUSTFLOAT fEntry11;
	FAUSTFLOAT fHslider34;
	FAUSTFLOAT fHslider35;
	FAUSTFLOAT fHslider36;
	FAUSTFLOAT fCheckbox16;
	FAUSTFLOAT fEntry12;
	FAUSTFLOAT fHslider37;
	FAUSTFLOAT fHslider38;
	FAUSTFLOAT fHslider39;
	FAUSTFLOAT fCheckbox17;
	FAUSTFLOAT fEntry13;
	FAUSTFLOAT fHslider40;
	FAUSTFLOAT fHslider41;
	FAUSTFLOAT fHslider42;
	FAUSTFLOAT fCheckbox18;
	FAUSTFLOAT fEntry14;
	FAUSTFLOAT fHslider43;
	FAUSTFLOAT fHslider44;
	FAUSTFLOAT fHslider45;
	FAUSTFLOAT fCheckbox19;
	FAUSTFLOAT fEntry15;
	FAUSTFLOAT fHslider46;
	FAUSTFLOAT fHslider47;
	FAUSTFLOAT fHslider48;
	FAUSTFLOAT fHslider49;
	FAUSTFLOAT fHslider50;
	float fRec7[2];
	float fRec8[2];
	float fRec9[2];
	float fRec10[2];
	float fRec11[2];
	float fRec12[2];
	float fRec13[2];
	float fRec14[2];
	float fRec15[2];
	float fRec16[2];
	float fConst29;
	float fRec17[2];
	float fRec18[2];
	float fRec19[2];
	float fRec20[2];
	float fRec21[2];
	float fRec22[2];
	float fRec23[2];
	float fRec24[2];
	float fRec25[2];
	float fRec26[2];
	float fRec27[2];
	float fRec28[2];
	float fRec29[2];
	float fRec30[2];
	float fRec31[2];
	float fRec32[2];
	float fRec33[2];
	float fRec34[2];
	float fRec35[2];
	float fRec36[2];
	float fRec37[2];
	float fRec38[2];
	float fRec39[2];
	float fRec40[2];
	float fRec41[2];
	float fRec42[2];
	float fRec43[2];
	float fRec44[2];
	float fRec45[2];
	float fRec46[2];
	float fRec47[2];
	float fRec48[2];
	float fRec49[2];
	float fRec50[2];
	float fRec51[2];
	float fRec52[2];
	float fRec53[2];
	float fRec54[2];
	float fRec55[2];
	float fRec56[2];
	float fRec57[2];
	float fRec58[2];
	float fRec59[2];
	float fRec60[2];
	float fRec61[2];
	float fRec62[2];
	float fRec63[2];
	float fRec64[2];
	float fRec65[2];
	float fRec66[2];
	float fRec67[2];
	float fRec68[2];
	float fRec69[2];
	float fRec70[2];
	float fRec71[2];
	float fRec72[2];
	float fRec73[2];
	float fRec74[2];
	float fRec75[2];
	float fRec76[2];
	float fRec77[2];
	float fRec78[2];
	float fRec79[2];
	float fRec80[2];
	float fRec81[2];
	float fRec82[2];
	float fRec83[2];
	float fRec84[2];
	float fRec85[2];
	float fRec86[2];
	float fRec87[2];
	float fRec88[2];
	float fRec89[2];
	float fRec90[2];
	float fRec91[2];
	float fRec92[2];
	float fRec93[2];
	float fRec94[2];
	float fRec95[2];
	float fRec96[2];
	float fRec97[2];
	float fRec98[2];
	float fRec99[2];
	float fRec100[2];
	float fRec101[2];
	float fRec102[2];
	float fRec103[2];
	float fRec104[2];
	float fRec105[2];
	float fRec106[2];
	float fRec107[2];
	float fRec108[2];
	float fRec109[2];
	float fRec110[2];
	float fRec111[2];
	float fRec112[2];
	float fRec113[2];
	float fRec114[2];
	float fRec115[2];
	float fRec116[2];
	float fRec117[2];
	float fRec118[2];
	float fRec119[2];
	float fRec120[2];
	float fRec121[2];
	float fRec122[2];
	float fRec123[2];
	float fRec124[2];
	float fRec125[2];
	float fRec126[2];
	float fRec127[2];
	float fRec128[2];
	float fRec129[2];
	float fRec130[2];
	float fRec131[2];
	float fRec132[2];
	float fRec133[2];
	float fRec134[2];
	float fRec135[2];
	float fRec136[2];
	float fRec137[2];
	float fRec138[2];
	float fRec139[2];
	float fRec140[2];
	float fRec141[2];
	float fRec142[2];
	float fRec143[2];
	float fRec144[2];
	float fRec145[2];
	float fRec146[2];
	float fRec147[2];
	float fRec148[2];
	float fRec149[2];
	float fRec150[2];
	float fRec151[2];
	float fRec152[2];
	float fRec153[2];
	float fRec154[2];
	float fRec155[2];
	float fRec156[2];
	float fRec157[2];
	float fRec158[2];
	float fRec159[2];
	float fRec160[2];
	float fRec161[2];
	float fRec162[2];
	float fRec163[2];
	float fRec164[2];
	float fRec165[2];
	float fRec166[2];
	float fRec167[2];
	float fRec168[2];
	float fRec169[2];
	float fRec170[2];
	float fRec171[2];
	float fRec172[2];
	float fRec173[2];
	float fRec174[2];
	float fRec175[2];
	float fRec176[2];
	float fRec177[2];
	float fRec178[2];
	float fRec179[2];
	float fRec180[2];
	float fRec181[2];
	float fRec182[2];
	float fRec183[2];
	float fRec184[2];
	float fRec185[2];
	float fRec186[2];
	float fRec187[2];
	float fRec188[2];
	float fRec189[2];
	float fRec190[2];
	float fRec191[2];
	float fRec192[2];
	float fRec193[2];
	float fRec194[2];
	float fRec195[2];
	float fRec196[2];
	float fRec197[2];
	float fRec198[2];
	float fConst30;
	float fConst31;
	float fRec199[2];
	float fRec5[2];
	float fConst32;
	float fRec6[2];
	float fRec200[2];
	float fRec201[2];
	float fConst33;
	float fConst34;
	float fRec202[2];
	float fRec3[2];
	float fConst35;
	float fRec4[2];
	float fRec203[2];
	float fRec204[2];
	float fRec2[2];
	float fRec0[2];
	float fConst36;
	float fRec1[2];
	float fRec205[2];
	float fRec206[2];
	float fConst37;
	float fConst38;
	float fConst39;
	float fConst40;
	float fRec207[2];
	float fRec208[2];
	float fConst41;
	FAUSTFLOAT fCheckbox20;
	float fConst42;
	float fConst43;
	float fConst44;
	float fRec209[2];
	float fVec0[2];
	float fConst45;
	float fRec210[2];
	FAUSTFLOAT fHslider51;
	float fRec219[2];
	float fRec220[2];
	float fRec221[2];
	float fRec222[2];
	float fRec223[2];
	float fRec224[2];
	float fRec225[2];
	float fRec226[2];
	float fRec227[2];
	float fRec228[2];
	float fRec229[2];
	float fRec230[2];
	float fRec231[2];
	float fRec232[2];
	float fRec233[2];
	float fRec234[2];
	float fRec235[2];
	float fRec236[2];
	float fRec237[2];
	float fRec238[2];
	float fRec239[2];
	float fRec240[2];
	float fRec241[2];
	float fRec242[2];
	float fRec243[2];
	float fRec244[2];
	float fRec245[2];
	float fRec246[2];
	float fRec247[2];
	float fRec248[2];
	float fRec249[2];
	float fRec250[2];
	float fRec251[2];
	float fRec252[2];
	float fRec253[2];
	float fRec254[2];
	float fRec255[2];
	float fRec256[2];
	float fRec257[2];
	float fRec258[2];
	float fRec259[2];
	float fRec260[2];
	float fRec261[2];
	float fRec262[2];
	float fRec263[2];
	float fRec264[2];
	float fRec265[2];
	float fRec266[2];
	float fRec267[2];
	float fRec268[2];
	float fRec269[2];
	float fRec270[2];
	float fRec271[2];
	float fRec272[2];
	float fRec273[2];
	float fRec274[2];
	float fRec275[2];
	float fRec276[2];
	float fRec277[2];
	float fRec278[2];
	float fRec279[2];
	float fRec280[2];
	float fRec281[2];
	float fRec282[2];
	float fRec283[2];
	float fRec284[2];
	float fRec285[2];
	float fRec286[2];
	float fRec287[2];
	float fRec288[2];
	float fRec289[2];
	float fRec290[2];
	float fRec291[2];
	float fRec292[2];
	float fRec293[2];
	float fRec294[2];
	float fRec295[2];
	float fRec296[2];
	float fRec297[2];
	float fRec298[2];
	float fRec299[2];
	float fRec300[2];
	float fRec301[2];
	float fRec302[2];
	float fRec303[2];
	float fRec304[2];
	float fRec305[2];
	float fRec306[2];
	float fRec307[2];
	float fRec308[2];
	float fRec309[2];
	float fRec310[2];
	float fRec311[2];
	float fRec312[2];
	float fRec313[2];
	float fRec314[2];
	float fRec315[2];
	float fRec316[2];
	float fRec317[2];
	float fRec318[2];
	float fRec319[2];
	float fRec320[2];
	float fRec321[2];
	float fRec322[2];
	float fRec323[2];
	float fRec324[2];
	float fRec325[2];
	float fRec326[2];
	float fRec327[2];
	float fRec328[2];
	float fRec329[2];
	float fRec330[2];
	float fRec331[2];
	float fRec332[2];
	float fRec333[2];
	float fRec334[2];
	float fRec335[2];
	float fRec336[2];
	float fRec337[2];
	float fRec338[2];
	float fRec339[2];
	float fRec340[2];
	float fRec341[2];
	float fRec342[2];
	float fRec343[2];
	float fRec344[2];
	float fRec345[2];
	float fRec346[2];
	float fRec347[2];
	float fRec348[2];
	float fRec349[2];
	float fRec350[2];
	float fRec351[2];
	float fRec352[2];
	float fRec353[2];
	float fRec354[2];
	float fRec355[2];
	float fRec356[2];
	float fRec357[2];
	float fRec358[2];
	float fRec359[2];
	float fRec360[2];
	float fRec361[2];
	float fRec362[2];
	float fRec363[2];
	float fRec364[2];
	float fRec365[2];
	float fRec366[2];
	float fRec367[2];
	float fRec368[2];
	float fRec369[2];
	float fRec370[2];
	float fRec371[2];
	float fRec372[2];
	float fRec373[2];
	float fRec374[2];
	float fRec375[2];
	float fRec376[2];
	float fRec377[2];
	float fRec378[2];
	float fRec379[2];
	float fRec380[2];
	float fRec381[2];
	float fRec382[2];
	float fRec383[2];
	float fRec384[2];
	float fRec385[2];
	float fRec386[2];
	float fRec387[2];
	float fRec388[2];
	float fRec389[2];
	float fRec390[2];
	float fRec391[2];
	float fRec392[2];
	float fRec393[2];
	float fRec394[2];
	float fRec395[2];
	float fRec396[2];
	float fRec397[2];
	float fRec398[2];
	float fRec399[2];
	float fRec400[2];
	float fRec401[2];
	float fRec402[2];
	float fRec403[2];
	float fRec404[2];
	float fRec405[2];
	float fRec406[2];
	float fRec407[2];
	float fRec408[2];
	float fRec409[2];
	float fRec410[2];
	float fRec411[2];
	float fRec217[2];
	float fRec218[2];
	float fRec412[2];
	float fRec413[2];
	float fRec414[2];
	float fRec215[2];
	float fRec216[2];
	float fRec415[2];
	float fRec416[2];
	float fRec214[2];
	float fRec212[2];
	float fRec213[2];
	float fRec417[2];
	float fRec418[2];
	float fRec419[2];
	float fRec420[2];
	float fRec421[2];
	float fVec1[2];
	float fRec422[2];
	float fConst46;
	float fConst47;
	float fRec211[2];
	FAUSTFLOAT fHslider52;
	float fVec2[2];
	float fConst48;
	float fRec423[2];
	int IOTA0;
	float fVec3[1024];
	float fConst49;
	int iConst50;
	float fVec4[1024];
	int iRec425[2];
	float fRec426[2];
	float fConst51;
	float fRec427[2];
	float fConst52;
	float fConst53;
	float fRec424[2];
	
 public:
	NothingFaustDsp() {
	}
	
	NothingFaustDsp(const NothingFaustDsp&) = default;
	
	virtual ~NothingFaustDsp() = default;
	
	NothingFaustDsp& operator=(const NothingFaustDsp&) = default;
	
	void metadata(Meta* m) { 
		m->declare("analyzers.lib/amp_follower_ar:author", "Jonatan Liljedahl, revised by Romain Michon");
		m->declare("analyzers.lib/analyzer_tpt_df:author", "Julius O. Smith III");
		m->declare("analyzers.lib/analyzer_tpt_df:license", "MIT");
		m->declare("analyzers.lib/name", "Faust Analyzer Library");
		m->declare("analyzers.lib/version", "1.6.5");
		m->declare("basics.lib/bypass1:author", "Julius Smith");
		m->declare("basics.lib/bypass2:author", "Julius Smith");
		m->declare("basics.lib/name", "Faust Basic Element Library");
		m->declare("basics.lib/peakholder:author", "Dario Sanfilippo");
		m->declare("basics.lib/peakholder:copyright", "Copyright (C) 2022 Dario Sanfilippo <sanfilippo.dario@gmail.com>");
		m->declare("basics.lib/peakholder:license", "LicenseRef-STK-4.3");
		m->declare("basics.lib/version", "1.23.10");
		m->declare("compile_options", "-lang cpp -fpga-mem-th 4 -ct 1 -cn NothingFaustDsp -es 1 -mcd 16 -mdd 1024 -mdy 33 -single -ftz 0");
		m->declare("compressors.lib/compression_gain_mono:author", "Julius O. Smith III");
		m->declare("compressors.lib/compression_gain_mono:copyright", "Copyright (C) 2014-2020 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("compressors.lib/compression_gain_mono:license", "LicenseRef-STK-4.3");
		m->declare("compressors.lib/compressor_stereo:author", "Julius O. Smith III");
		m->declare("compressors.lib/compressor_stereo:copyright", "Copyright (C) 2014-2020 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("compressors.lib/compressor_stereo:license", "LicenseRef-STK-4.3");
		m->declare("compressors.lib/limiter_lad_N:author", "Dario Sanfilippo");
		m->declare("compressors.lib/limiter_lad_N:copyright", "Copyright (C) 2020 Dario Sanfilippo       <sanfilippo.dario@gmail.com>");
		m->declare("compressors.lib/limiter_lad_N:license", "GPL-3.0-only");
		m->declare("compressors.lib/name", "Faust Compressor Effect Library");
		m->declare("compressors.lib/version", "1.7.3");
		m->declare("filename", "NothingFaust.dsp");
		m->declare("filters.lib/_tanhalf:author", "Julius O. Smith III");
		m->declare("filters.lib/_tanhalf:license", "MIT");
		m->declare("filters.lib/_tpt_df:author", "Julius O. Smith III");
		m->declare("filters.lib/_tpt_df:license", "MIT");
		m->declare("filters.lib/filterbank_tpt_df:author", "Julius O. Smith III");
		m->declare("filters.lib/filterbank_tpt_df:license", "MIT");
		m->declare("filters.lib/fir:author", "Julius O. Smith III");
		m->declare("filters.lib/fir:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/fir:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/high_shelf:author", "Julius O. Smith III");
		m->declare("filters.lib/high_shelf:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/high_shelf:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/highpass:author", "Julius O. Smith III");
		m->declare("filters.lib/highpass:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/highpass:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/highpass_tpt_df:author", "Julius O. Smith III");
		m->declare("filters.lib/highpass_tpt_df:license", "MIT");
		m->declare("filters.lib/highshelf:author", "Julius O. Smith III");
		m->declare("filters.lib/highshelf:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/highshelf:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/iir:author", "Julius O. Smith III");
		m->declare("filters.lib/iir:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/iir:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/low_shelf:author", "Julius O. Smith III");
		m->declare("filters.lib/low_shelf:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/low_shelf:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/lowpass0_highpass1:author", "Julius O. Smith III");
		m->declare("filters.lib/lowpass0_highpass1:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/lowpass0_highpass1:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/lowpass:author", "Julius O. Smith III");
		m->declare("filters.lib/lowpass:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/lowpass:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/lowpass_tpt_df:author", "Julius O. Smith III");
		m->declare("filters.lib/lowpass_tpt_df:license", "MIT");
		m->declare("filters.lib/lowshelf:author", "Julius O. Smith III");
		m->declare("filters.lib/lowshelf:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/lowshelf:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/name", "Faust Filters Library");
		m->declare("filters.lib/peak_eq:author", "Julius O. Smith III");
		m->declare("filters.lib/peak_eq:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/peak_eq:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/resonhp:author", "Julius O. Smith III");
		m->declare("filters.lib/resonhp:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/resonhp:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/resonlp:author", "Julius O. Smith III");
		m->declare("filters.lib/resonlp:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/resonlp:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/svf:author", "Oleg Nesterov");
		m->declare("filters.lib/svf:copyright", "Copyright (C) 2020 Oleg Nesterov <oleg@redhat.com>");
		m->declare("filters.lib/svf:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/tf1:author", "Julius O. Smith III");
		m->declare("filters.lib/tf1:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/tf1:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/tf1s:author", "Julius O. Smith III");
		m->declare("filters.lib/tf1s:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/tf1s:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/tf1s_df:author", "Julius O. Smith III");
		m->declare("filters.lib/tf1s_df:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/tf1s_df:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/tf2:author", "Julius O. Smith III");
		m->declare("filters.lib/tf2:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/tf2:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/tf2s:author", "Julius O. Smith III");
		m->declare("filters.lib/tf2s:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/tf2s:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/tf2s_df:author", "Julius O. Smith III");
		m->declare("filters.lib/tf2s_df:copyright", "Copyright (C) 2003-2019 by Julius O. Smith III <jos@ccrma.stanford.edu>");
		m->declare("filters.lib/tf2s_df:license", "LicenseRef-STK-4.3");
		m->declare("filters.lib/version", "1.13.7");
		m->declare("maths.lib/author", "GRAME");
		m->declare("maths.lib/copyright", "GRAME");
		m->declare("maths.lib/license", "LicenseRef-LGPL-2.1-or-later-with-Faust-exception");
		m->declare("maths.lib/name", "Faust Math Library");
		m->declare("maths.lib/version", "2.9.6");
		m->declare("name", "Nothing Faust DSP");
		m->declare("platform.lib/name", "Generic Platform Library");
		m->declare("platform.lib/version", "1.3.2");
		m->declare("routes.lib/name", "Faust Signal Routing Library");
		m->declare("routes.lib/version", "1.4.1");
		m->declare("signals.lib/name", "Faust Routing Library");
		m->declare("signals.lib/onePoleSwitching:author", "Jonatan Liljedahl, revised by Dario Sanfilippo");
		m->declare("signals.lib/onePoleSwitching:licence", "LicenseRef-STK-4.3");
		m->declare("signals.lib/version", "1.8.3");
		m->declare("version", "2.0");
	}

	virtual int getNumInputs() {
		return 2;
	}
	virtual int getNumOutputs() {
		return 2;
	}
	
	static void classInit(int) {
	}
	
	virtual void instanceConstants(int sample_rate) {
		fSampleRate = sample_rate;
		fConst0 = std::min<float>(1.92e+05f, std::max<float>(5e+01f, static_cast<float>(fSampleRate)));
		fConst1 = 0.499f * fConst0;
		fConst2 = std::max<float>(0.001f, std::min<float>(3.5e+03f, fConst1)) / fConst0;
		fConst3 = std::tan(std::max<float>(0.0f, std::min<float>(3.1415927f * fConst2, 1.5676547f)));
		fConst4 = fConst0 * std::sin(6.2831855f * fConst2);
		fConst5 = 21991.148f / fConst4;
		fConst6 = std::min<float>(3.4028235e+38f, 1.0f / (fConst3 * (fConst5 + fConst3) + 1.0f));
		fConst7 = std::tan(std::max<float>(0.0f, std::min<float>(28274.334f / fConst0, 1.5676547f)));
		fConst8 = fConst7 + 1.0f;
		fConst9 = fConst7 * std::min<float>(3.4028235e+38f, 1.0f / (fConst7 * fConst8 + 1.0f));
		fConst10 = 2.0f * fConst9;
		fConst11 = std::min<float>(3.4028235e+38f, 1.0f / fConst8);
		fConst12 = fConst7 * fConst11;
		fConst13 = 2.0f * fConst12;
		fConst14 = std::tan(std::max<float>(0.0f, std::min<float>(282.74335f / fConst0, 1.5676547f)));
		fConst15 = -1.0f - fConst14;
		fConst16 = fConst14 + 1.0f;
		fConst17 = fConst14 * std::min<float>(3.4028235e+38f, 1.0f / (fConst14 * fConst16 + 1.0f));
		fConst18 = 2.0f * fConst17;
		fConst19 = std::min<float>(3.4028235e+38f, 1.0f / fConst16);
		fConst20 = std::tan(std::max<float>(0.0f, std::min<float>(314.15927f / fConst0, 1.5676547f)));
		fConst21 = -1.0f - fConst20;
		fConst22 = fConst20 + 1.0f;
		fConst23 = fConst20 * std::min<float>(3.4028235e+38f, 1.0f / (fConst20 * fConst22 + 1.0f));
		fConst24 = 2.0f * fConst23;
		fConst25 = std::min<float>(3.4028235e+38f, 1.0f / fConst22);
		fConst26 = 3.1415927f / fConst0;
		fConst27 = 0.45f * fConst0;
		fConst28 = 6.2831855f / fConst0;
		fConst29 = 99.58178f / fConst0;
		fConst30 = fConst20 * fConst25;
		fConst31 = 2.0f * fConst30;
		fConst32 = 2.0f * fConst20;
		fConst33 = fConst14 * fConst19;
		fConst34 = 2.0f * fConst33;
		fConst35 = 2.0f * fConst14;
		fConst36 = 2.0f * fConst7;
		fConst37 = std::max<float>(std::fabs(fConst5), 1.0f);
		fConst38 = 1.0f / fConst37;
		fConst39 = fConst37 * fConst3;
		fConst40 = fConst39 * fConst6;
		fConst41 = 29325.668f / fConst4;
		fConst42 = std::tan(std::max<float>(0.0f, std::min<float>(376.99112f / fConst0, 1.5676547f)));
		fConst43 = fConst42 * std::min<float>(3.4028235e+38f, 1.0f / (fConst42 + 1.0f));
		fConst44 = 2.0f * fConst43;
		fConst45 = std::exp(-(2e+01f / fConst0));
		fConst46 = std::exp(-(6.6666665f / fConst0));
		fConst47 = std::exp(-(5e+01f / fConst0));
		fConst48 = std::exp(-(1e+02f / fConst0));
		fConst49 = 0.004f * fConst0;
		iConst50 = static_cast<int>(fConst49);
		fConst51 = std::exp(-(1e+03f / fConst0));
		fConst52 = std::exp(-(1e+01f / fConst0));
		fConst53 = 1.0f - fConst52;
	}
	
	virtual void instanceResetUserInterface() {
		fCheckbox0 = static_cast<FAUSTFLOAT>(0.0f);
		fCheckbox1 = static_cast<FAUSTFLOAT>(0.0f);
		fCheckbox2 = static_cast<FAUSTFLOAT>(0.0f);
		fCheckbox3 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider0 = static_cast<FAUSTFLOAT>(0.0f);
		fCheckbox4 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry0 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider1 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider2 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider3 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox5 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry1 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider4 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider5 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider6 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox6 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry2 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider7 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider8 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider9 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox7 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry3 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider10 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider11 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider12 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox8 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry4 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider13 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider14 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider15 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox9 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry5 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider16 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider17 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider18 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox10 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry6 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider19 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider20 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider21 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox11 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry7 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider22 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider23 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider24 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox12 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry8 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider25 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider26 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider27 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox13 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry9 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider28 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider29 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider30 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox14 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry10 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider31 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider32 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider33 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox15 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry11 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider34 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider35 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider36 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox16 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry12 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider37 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider38 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider39 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox17 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry13 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider40 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider41 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider42 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox18 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry14 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider43 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider44 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider45 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox19 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry15 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider46 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider47 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider48 = static_cast<FAUSTFLOAT>(1.0f);
		fHslider49 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider50 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox20 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider51 = static_cast<FAUSTFLOAT>(2.0f);
		fHslider52 = static_cast<FAUSTFLOAT>(-18.0f);
	}
	
	virtual void instanceClear() {
		for (int l0 = 0; l0 < 2; l0 = faust_wrap_add(l0, 1)) {
			fRec7[l0] = 0.0f;
		}
		for (int l1 = 0; l1 < 2; l1 = faust_wrap_add(l1, 1)) {
			fRec8[l1] = 0.0f;
		}
		for (int l2 = 0; l2 < 2; l2 = faust_wrap_add(l2, 1)) {
			fRec9[l2] = 0.0f;
		}
		for (int l3 = 0; l3 < 2; l3 = faust_wrap_add(l3, 1)) {
			fRec10[l3] = 0.0f;
		}
		for (int l4 = 0; l4 < 2; l4 = faust_wrap_add(l4, 1)) {
			fRec11[l4] = 0.0f;
		}
		for (int l5 = 0; l5 < 2; l5 = faust_wrap_add(l5, 1)) {
			fRec12[l5] = 0.0f;
		}
		for (int l6 = 0; l6 < 2; l6 = faust_wrap_add(l6, 1)) {
			fRec13[l6] = 0.0f;
		}
		for (int l7 = 0; l7 < 2; l7 = faust_wrap_add(l7, 1)) {
			fRec14[l7] = 0.0f;
		}
		for (int l8 = 0; l8 < 2; l8 = faust_wrap_add(l8, 1)) {
			fRec15[l8] = 0.0f;
		}
		for (int l9 = 0; l9 < 2; l9 = faust_wrap_add(l9, 1)) {
			fRec16[l9] = 0.0f;
		}
		for (int l10 = 0; l10 < 2; l10 = faust_wrap_add(l10, 1)) {
			fRec17[l10] = 0.0f;
		}
		for (int l11 = 0; l11 < 2; l11 = faust_wrap_add(l11, 1)) {
			fRec18[l11] = 0.0f;
		}
		for (int l12 = 0; l12 < 2; l12 = faust_wrap_add(l12, 1)) {
			fRec19[l12] = 0.0f;
		}
		for (int l13 = 0; l13 < 2; l13 = faust_wrap_add(l13, 1)) {
			fRec20[l13] = 0.0f;
		}
		for (int l14 = 0; l14 < 2; l14 = faust_wrap_add(l14, 1)) {
			fRec21[l14] = 0.0f;
		}
		for (int l15 = 0; l15 < 2; l15 = faust_wrap_add(l15, 1)) {
			fRec22[l15] = 0.0f;
		}
		for (int l16 = 0; l16 < 2; l16 = faust_wrap_add(l16, 1)) {
			fRec23[l16] = 0.0f;
		}
		for (int l17 = 0; l17 < 2; l17 = faust_wrap_add(l17, 1)) {
			fRec24[l17] = 0.0f;
		}
		for (int l18 = 0; l18 < 2; l18 = faust_wrap_add(l18, 1)) {
			fRec25[l18] = 0.0f;
		}
		for (int l19 = 0; l19 < 2; l19 = faust_wrap_add(l19, 1)) {
			fRec26[l19] = 0.0f;
		}
		for (int l20 = 0; l20 < 2; l20 = faust_wrap_add(l20, 1)) {
			fRec27[l20] = 0.0f;
		}
		for (int l21 = 0; l21 < 2; l21 = faust_wrap_add(l21, 1)) {
			fRec28[l21] = 0.0f;
		}
		for (int l22 = 0; l22 < 2; l22 = faust_wrap_add(l22, 1)) {
			fRec29[l22] = 0.0f;
		}
		for (int l23 = 0; l23 < 2; l23 = faust_wrap_add(l23, 1)) {
			fRec30[l23] = 0.0f;
		}
		for (int l24 = 0; l24 < 2; l24 = faust_wrap_add(l24, 1)) {
			fRec31[l24] = 0.0f;
		}
		for (int l25 = 0; l25 < 2; l25 = faust_wrap_add(l25, 1)) {
			fRec32[l25] = 0.0f;
		}
		for (int l26 = 0; l26 < 2; l26 = faust_wrap_add(l26, 1)) {
			fRec33[l26] = 0.0f;
		}
		for (int l27 = 0; l27 < 2; l27 = faust_wrap_add(l27, 1)) {
			fRec34[l27] = 0.0f;
		}
		for (int l28 = 0; l28 < 2; l28 = faust_wrap_add(l28, 1)) {
			fRec35[l28] = 0.0f;
		}
		for (int l29 = 0; l29 < 2; l29 = faust_wrap_add(l29, 1)) {
			fRec36[l29] = 0.0f;
		}
		for (int l30 = 0; l30 < 2; l30 = faust_wrap_add(l30, 1)) {
			fRec37[l30] = 0.0f;
		}
		for (int l31 = 0; l31 < 2; l31 = faust_wrap_add(l31, 1)) {
			fRec38[l31] = 0.0f;
		}
		for (int l32 = 0; l32 < 2; l32 = faust_wrap_add(l32, 1)) {
			fRec39[l32] = 0.0f;
		}
		for (int l33 = 0; l33 < 2; l33 = faust_wrap_add(l33, 1)) {
			fRec40[l33] = 0.0f;
		}
		for (int l34 = 0; l34 < 2; l34 = faust_wrap_add(l34, 1)) {
			fRec41[l34] = 0.0f;
		}
		for (int l35 = 0; l35 < 2; l35 = faust_wrap_add(l35, 1)) {
			fRec42[l35] = 0.0f;
		}
		for (int l36 = 0; l36 < 2; l36 = faust_wrap_add(l36, 1)) {
			fRec43[l36] = 0.0f;
		}
		for (int l37 = 0; l37 < 2; l37 = faust_wrap_add(l37, 1)) {
			fRec44[l37] = 0.0f;
		}
		for (int l38 = 0; l38 < 2; l38 = faust_wrap_add(l38, 1)) {
			fRec45[l38] = 0.0f;
		}
		for (int l39 = 0; l39 < 2; l39 = faust_wrap_add(l39, 1)) {
			fRec46[l39] = 0.0f;
		}
		for (int l40 = 0; l40 < 2; l40 = faust_wrap_add(l40, 1)) {
			fRec47[l40] = 0.0f;
		}
		for (int l41 = 0; l41 < 2; l41 = faust_wrap_add(l41, 1)) {
			fRec48[l41] = 0.0f;
		}
		for (int l42 = 0; l42 < 2; l42 = faust_wrap_add(l42, 1)) {
			fRec49[l42] = 0.0f;
		}
		for (int l43 = 0; l43 < 2; l43 = faust_wrap_add(l43, 1)) {
			fRec50[l43] = 0.0f;
		}
		for (int l44 = 0; l44 < 2; l44 = faust_wrap_add(l44, 1)) {
			fRec51[l44] = 0.0f;
		}
		for (int l45 = 0; l45 < 2; l45 = faust_wrap_add(l45, 1)) {
			fRec52[l45] = 0.0f;
		}
		for (int l46 = 0; l46 < 2; l46 = faust_wrap_add(l46, 1)) {
			fRec53[l46] = 0.0f;
		}
		for (int l47 = 0; l47 < 2; l47 = faust_wrap_add(l47, 1)) {
			fRec54[l47] = 0.0f;
		}
		for (int l48 = 0; l48 < 2; l48 = faust_wrap_add(l48, 1)) {
			fRec55[l48] = 0.0f;
		}
		for (int l49 = 0; l49 < 2; l49 = faust_wrap_add(l49, 1)) {
			fRec56[l49] = 0.0f;
		}
		for (int l50 = 0; l50 < 2; l50 = faust_wrap_add(l50, 1)) {
			fRec57[l50] = 0.0f;
		}
		for (int l51 = 0; l51 < 2; l51 = faust_wrap_add(l51, 1)) {
			fRec58[l51] = 0.0f;
		}
		for (int l52 = 0; l52 < 2; l52 = faust_wrap_add(l52, 1)) {
			fRec59[l52] = 0.0f;
		}
		for (int l53 = 0; l53 < 2; l53 = faust_wrap_add(l53, 1)) {
			fRec60[l53] = 0.0f;
		}
		for (int l54 = 0; l54 < 2; l54 = faust_wrap_add(l54, 1)) {
			fRec61[l54] = 0.0f;
		}
		for (int l55 = 0; l55 < 2; l55 = faust_wrap_add(l55, 1)) {
			fRec62[l55] = 0.0f;
		}
		for (int l56 = 0; l56 < 2; l56 = faust_wrap_add(l56, 1)) {
			fRec63[l56] = 0.0f;
		}
		for (int l57 = 0; l57 < 2; l57 = faust_wrap_add(l57, 1)) {
			fRec64[l57] = 0.0f;
		}
		for (int l58 = 0; l58 < 2; l58 = faust_wrap_add(l58, 1)) {
			fRec65[l58] = 0.0f;
		}
		for (int l59 = 0; l59 < 2; l59 = faust_wrap_add(l59, 1)) {
			fRec66[l59] = 0.0f;
		}
		for (int l60 = 0; l60 < 2; l60 = faust_wrap_add(l60, 1)) {
			fRec67[l60] = 0.0f;
		}
		for (int l61 = 0; l61 < 2; l61 = faust_wrap_add(l61, 1)) {
			fRec68[l61] = 0.0f;
		}
		for (int l62 = 0; l62 < 2; l62 = faust_wrap_add(l62, 1)) {
			fRec69[l62] = 0.0f;
		}
		for (int l63 = 0; l63 < 2; l63 = faust_wrap_add(l63, 1)) {
			fRec70[l63] = 0.0f;
		}
		for (int l64 = 0; l64 < 2; l64 = faust_wrap_add(l64, 1)) {
			fRec71[l64] = 0.0f;
		}
		for (int l65 = 0; l65 < 2; l65 = faust_wrap_add(l65, 1)) {
			fRec72[l65] = 0.0f;
		}
		for (int l66 = 0; l66 < 2; l66 = faust_wrap_add(l66, 1)) {
			fRec73[l66] = 0.0f;
		}
		for (int l67 = 0; l67 < 2; l67 = faust_wrap_add(l67, 1)) {
			fRec74[l67] = 0.0f;
		}
		for (int l68 = 0; l68 < 2; l68 = faust_wrap_add(l68, 1)) {
			fRec75[l68] = 0.0f;
		}
		for (int l69 = 0; l69 < 2; l69 = faust_wrap_add(l69, 1)) {
			fRec76[l69] = 0.0f;
		}
		for (int l70 = 0; l70 < 2; l70 = faust_wrap_add(l70, 1)) {
			fRec77[l70] = 0.0f;
		}
		for (int l71 = 0; l71 < 2; l71 = faust_wrap_add(l71, 1)) {
			fRec78[l71] = 0.0f;
		}
		for (int l72 = 0; l72 < 2; l72 = faust_wrap_add(l72, 1)) {
			fRec79[l72] = 0.0f;
		}
		for (int l73 = 0; l73 < 2; l73 = faust_wrap_add(l73, 1)) {
			fRec80[l73] = 0.0f;
		}
		for (int l74 = 0; l74 < 2; l74 = faust_wrap_add(l74, 1)) {
			fRec81[l74] = 0.0f;
		}
		for (int l75 = 0; l75 < 2; l75 = faust_wrap_add(l75, 1)) {
			fRec82[l75] = 0.0f;
		}
		for (int l76 = 0; l76 < 2; l76 = faust_wrap_add(l76, 1)) {
			fRec83[l76] = 0.0f;
		}
		for (int l77 = 0; l77 < 2; l77 = faust_wrap_add(l77, 1)) {
			fRec84[l77] = 0.0f;
		}
		for (int l78 = 0; l78 < 2; l78 = faust_wrap_add(l78, 1)) {
			fRec85[l78] = 0.0f;
		}
		for (int l79 = 0; l79 < 2; l79 = faust_wrap_add(l79, 1)) {
			fRec86[l79] = 0.0f;
		}
		for (int l80 = 0; l80 < 2; l80 = faust_wrap_add(l80, 1)) {
			fRec87[l80] = 0.0f;
		}
		for (int l81 = 0; l81 < 2; l81 = faust_wrap_add(l81, 1)) {
			fRec88[l81] = 0.0f;
		}
		for (int l82 = 0; l82 < 2; l82 = faust_wrap_add(l82, 1)) {
			fRec89[l82] = 0.0f;
		}
		for (int l83 = 0; l83 < 2; l83 = faust_wrap_add(l83, 1)) {
			fRec90[l83] = 0.0f;
		}
		for (int l84 = 0; l84 < 2; l84 = faust_wrap_add(l84, 1)) {
			fRec91[l84] = 0.0f;
		}
		for (int l85 = 0; l85 < 2; l85 = faust_wrap_add(l85, 1)) {
			fRec92[l85] = 0.0f;
		}
		for (int l86 = 0; l86 < 2; l86 = faust_wrap_add(l86, 1)) {
			fRec93[l86] = 0.0f;
		}
		for (int l87 = 0; l87 < 2; l87 = faust_wrap_add(l87, 1)) {
			fRec94[l87] = 0.0f;
		}
		for (int l88 = 0; l88 < 2; l88 = faust_wrap_add(l88, 1)) {
			fRec95[l88] = 0.0f;
		}
		for (int l89 = 0; l89 < 2; l89 = faust_wrap_add(l89, 1)) {
			fRec96[l89] = 0.0f;
		}
		for (int l90 = 0; l90 < 2; l90 = faust_wrap_add(l90, 1)) {
			fRec97[l90] = 0.0f;
		}
		for (int l91 = 0; l91 < 2; l91 = faust_wrap_add(l91, 1)) {
			fRec98[l91] = 0.0f;
		}
		for (int l92 = 0; l92 < 2; l92 = faust_wrap_add(l92, 1)) {
			fRec99[l92] = 0.0f;
		}
		for (int l93 = 0; l93 < 2; l93 = faust_wrap_add(l93, 1)) {
			fRec100[l93] = 0.0f;
		}
		for (int l94 = 0; l94 < 2; l94 = faust_wrap_add(l94, 1)) {
			fRec101[l94] = 0.0f;
		}
		for (int l95 = 0; l95 < 2; l95 = faust_wrap_add(l95, 1)) {
			fRec102[l95] = 0.0f;
		}
		for (int l96 = 0; l96 < 2; l96 = faust_wrap_add(l96, 1)) {
			fRec103[l96] = 0.0f;
		}
		for (int l97 = 0; l97 < 2; l97 = faust_wrap_add(l97, 1)) {
			fRec104[l97] = 0.0f;
		}
		for (int l98 = 0; l98 < 2; l98 = faust_wrap_add(l98, 1)) {
			fRec105[l98] = 0.0f;
		}
		for (int l99 = 0; l99 < 2; l99 = faust_wrap_add(l99, 1)) {
			fRec106[l99] = 0.0f;
		}
		for (int l100 = 0; l100 < 2; l100 = faust_wrap_add(l100, 1)) {
			fRec107[l100] = 0.0f;
		}
		for (int l101 = 0; l101 < 2; l101 = faust_wrap_add(l101, 1)) {
			fRec108[l101] = 0.0f;
		}
		for (int l102 = 0; l102 < 2; l102 = faust_wrap_add(l102, 1)) {
			fRec109[l102] = 0.0f;
		}
		for (int l103 = 0; l103 < 2; l103 = faust_wrap_add(l103, 1)) {
			fRec110[l103] = 0.0f;
		}
		for (int l104 = 0; l104 < 2; l104 = faust_wrap_add(l104, 1)) {
			fRec111[l104] = 0.0f;
		}
		for (int l105 = 0; l105 < 2; l105 = faust_wrap_add(l105, 1)) {
			fRec112[l105] = 0.0f;
		}
		for (int l106 = 0; l106 < 2; l106 = faust_wrap_add(l106, 1)) {
			fRec113[l106] = 0.0f;
		}
		for (int l107 = 0; l107 < 2; l107 = faust_wrap_add(l107, 1)) {
			fRec114[l107] = 0.0f;
		}
		for (int l108 = 0; l108 < 2; l108 = faust_wrap_add(l108, 1)) {
			fRec115[l108] = 0.0f;
		}
		for (int l109 = 0; l109 < 2; l109 = faust_wrap_add(l109, 1)) {
			fRec116[l109] = 0.0f;
		}
		for (int l110 = 0; l110 < 2; l110 = faust_wrap_add(l110, 1)) {
			fRec117[l110] = 0.0f;
		}
		for (int l111 = 0; l111 < 2; l111 = faust_wrap_add(l111, 1)) {
			fRec118[l111] = 0.0f;
		}
		for (int l112 = 0; l112 < 2; l112 = faust_wrap_add(l112, 1)) {
			fRec119[l112] = 0.0f;
		}
		for (int l113 = 0; l113 < 2; l113 = faust_wrap_add(l113, 1)) {
			fRec120[l113] = 0.0f;
		}
		for (int l114 = 0; l114 < 2; l114 = faust_wrap_add(l114, 1)) {
			fRec121[l114] = 0.0f;
		}
		for (int l115 = 0; l115 < 2; l115 = faust_wrap_add(l115, 1)) {
			fRec122[l115] = 0.0f;
		}
		for (int l116 = 0; l116 < 2; l116 = faust_wrap_add(l116, 1)) {
			fRec123[l116] = 0.0f;
		}
		for (int l117 = 0; l117 < 2; l117 = faust_wrap_add(l117, 1)) {
			fRec124[l117] = 0.0f;
		}
		for (int l118 = 0; l118 < 2; l118 = faust_wrap_add(l118, 1)) {
			fRec125[l118] = 0.0f;
		}
		for (int l119 = 0; l119 < 2; l119 = faust_wrap_add(l119, 1)) {
			fRec126[l119] = 0.0f;
		}
		for (int l120 = 0; l120 < 2; l120 = faust_wrap_add(l120, 1)) {
			fRec127[l120] = 0.0f;
		}
		for (int l121 = 0; l121 < 2; l121 = faust_wrap_add(l121, 1)) {
			fRec128[l121] = 0.0f;
		}
		for (int l122 = 0; l122 < 2; l122 = faust_wrap_add(l122, 1)) {
			fRec129[l122] = 0.0f;
		}
		for (int l123 = 0; l123 < 2; l123 = faust_wrap_add(l123, 1)) {
			fRec130[l123] = 0.0f;
		}
		for (int l124 = 0; l124 < 2; l124 = faust_wrap_add(l124, 1)) {
			fRec131[l124] = 0.0f;
		}
		for (int l125 = 0; l125 < 2; l125 = faust_wrap_add(l125, 1)) {
			fRec132[l125] = 0.0f;
		}
		for (int l126 = 0; l126 < 2; l126 = faust_wrap_add(l126, 1)) {
			fRec133[l126] = 0.0f;
		}
		for (int l127 = 0; l127 < 2; l127 = faust_wrap_add(l127, 1)) {
			fRec134[l127] = 0.0f;
		}
		for (int l128 = 0; l128 < 2; l128 = faust_wrap_add(l128, 1)) {
			fRec135[l128] = 0.0f;
		}
		for (int l129 = 0; l129 < 2; l129 = faust_wrap_add(l129, 1)) {
			fRec136[l129] = 0.0f;
		}
		for (int l130 = 0; l130 < 2; l130 = faust_wrap_add(l130, 1)) {
			fRec137[l130] = 0.0f;
		}
		for (int l131 = 0; l131 < 2; l131 = faust_wrap_add(l131, 1)) {
			fRec138[l131] = 0.0f;
		}
		for (int l132 = 0; l132 < 2; l132 = faust_wrap_add(l132, 1)) {
			fRec139[l132] = 0.0f;
		}
		for (int l133 = 0; l133 < 2; l133 = faust_wrap_add(l133, 1)) {
			fRec140[l133] = 0.0f;
		}
		for (int l134 = 0; l134 < 2; l134 = faust_wrap_add(l134, 1)) {
			fRec141[l134] = 0.0f;
		}
		for (int l135 = 0; l135 < 2; l135 = faust_wrap_add(l135, 1)) {
			fRec142[l135] = 0.0f;
		}
		for (int l136 = 0; l136 < 2; l136 = faust_wrap_add(l136, 1)) {
			fRec143[l136] = 0.0f;
		}
		for (int l137 = 0; l137 < 2; l137 = faust_wrap_add(l137, 1)) {
			fRec144[l137] = 0.0f;
		}
		for (int l138 = 0; l138 < 2; l138 = faust_wrap_add(l138, 1)) {
			fRec145[l138] = 0.0f;
		}
		for (int l139 = 0; l139 < 2; l139 = faust_wrap_add(l139, 1)) {
			fRec146[l139] = 0.0f;
		}
		for (int l140 = 0; l140 < 2; l140 = faust_wrap_add(l140, 1)) {
			fRec147[l140] = 0.0f;
		}
		for (int l141 = 0; l141 < 2; l141 = faust_wrap_add(l141, 1)) {
			fRec148[l141] = 0.0f;
		}
		for (int l142 = 0; l142 < 2; l142 = faust_wrap_add(l142, 1)) {
			fRec149[l142] = 0.0f;
		}
		for (int l143 = 0; l143 < 2; l143 = faust_wrap_add(l143, 1)) {
			fRec150[l143] = 0.0f;
		}
		for (int l144 = 0; l144 < 2; l144 = faust_wrap_add(l144, 1)) {
			fRec151[l144] = 0.0f;
		}
		for (int l145 = 0; l145 < 2; l145 = faust_wrap_add(l145, 1)) {
			fRec152[l145] = 0.0f;
		}
		for (int l146 = 0; l146 < 2; l146 = faust_wrap_add(l146, 1)) {
			fRec153[l146] = 0.0f;
		}
		for (int l147 = 0; l147 < 2; l147 = faust_wrap_add(l147, 1)) {
			fRec154[l147] = 0.0f;
		}
		for (int l148 = 0; l148 < 2; l148 = faust_wrap_add(l148, 1)) {
			fRec155[l148] = 0.0f;
		}
		for (int l149 = 0; l149 < 2; l149 = faust_wrap_add(l149, 1)) {
			fRec156[l149] = 0.0f;
		}
		for (int l150 = 0; l150 < 2; l150 = faust_wrap_add(l150, 1)) {
			fRec157[l150] = 0.0f;
		}
		for (int l151 = 0; l151 < 2; l151 = faust_wrap_add(l151, 1)) {
			fRec158[l151] = 0.0f;
		}
		for (int l152 = 0; l152 < 2; l152 = faust_wrap_add(l152, 1)) {
			fRec159[l152] = 0.0f;
		}
		for (int l153 = 0; l153 < 2; l153 = faust_wrap_add(l153, 1)) {
			fRec160[l153] = 0.0f;
		}
		for (int l154 = 0; l154 < 2; l154 = faust_wrap_add(l154, 1)) {
			fRec161[l154] = 0.0f;
		}
		for (int l155 = 0; l155 < 2; l155 = faust_wrap_add(l155, 1)) {
			fRec162[l155] = 0.0f;
		}
		for (int l156 = 0; l156 < 2; l156 = faust_wrap_add(l156, 1)) {
			fRec163[l156] = 0.0f;
		}
		for (int l157 = 0; l157 < 2; l157 = faust_wrap_add(l157, 1)) {
			fRec164[l157] = 0.0f;
		}
		for (int l158 = 0; l158 < 2; l158 = faust_wrap_add(l158, 1)) {
			fRec165[l158] = 0.0f;
		}
		for (int l159 = 0; l159 < 2; l159 = faust_wrap_add(l159, 1)) {
			fRec166[l159] = 0.0f;
		}
		for (int l160 = 0; l160 < 2; l160 = faust_wrap_add(l160, 1)) {
			fRec167[l160] = 0.0f;
		}
		for (int l161 = 0; l161 < 2; l161 = faust_wrap_add(l161, 1)) {
			fRec168[l161] = 0.0f;
		}
		for (int l162 = 0; l162 < 2; l162 = faust_wrap_add(l162, 1)) {
			fRec169[l162] = 0.0f;
		}
		for (int l163 = 0; l163 < 2; l163 = faust_wrap_add(l163, 1)) {
			fRec170[l163] = 0.0f;
		}
		for (int l164 = 0; l164 < 2; l164 = faust_wrap_add(l164, 1)) {
			fRec171[l164] = 0.0f;
		}
		for (int l165 = 0; l165 < 2; l165 = faust_wrap_add(l165, 1)) {
			fRec172[l165] = 0.0f;
		}
		for (int l166 = 0; l166 < 2; l166 = faust_wrap_add(l166, 1)) {
			fRec173[l166] = 0.0f;
		}
		for (int l167 = 0; l167 < 2; l167 = faust_wrap_add(l167, 1)) {
			fRec174[l167] = 0.0f;
		}
		for (int l168 = 0; l168 < 2; l168 = faust_wrap_add(l168, 1)) {
			fRec175[l168] = 0.0f;
		}
		for (int l169 = 0; l169 < 2; l169 = faust_wrap_add(l169, 1)) {
			fRec176[l169] = 0.0f;
		}
		for (int l170 = 0; l170 < 2; l170 = faust_wrap_add(l170, 1)) {
			fRec177[l170] = 0.0f;
		}
		for (int l171 = 0; l171 < 2; l171 = faust_wrap_add(l171, 1)) {
			fRec178[l171] = 0.0f;
		}
		for (int l172 = 0; l172 < 2; l172 = faust_wrap_add(l172, 1)) {
			fRec179[l172] = 0.0f;
		}
		for (int l173 = 0; l173 < 2; l173 = faust_wrap_add(l173, 1)) {
			fRec180[l173] = 0.0f;
		}
		for (int l174 = 0; l174 < 2; l174 = faust_wrap_add(l174, 1)) {
			fRec181[l174] = 0.0f;
		}
		for (int l175 = 0; l175 < 2; l175 = faust_wrap_add(l175, 1)) {
			fRec182[l175] = 0.0f;
		}
		for (int l176 = 0; l176 < 2; l176 = faust_wrap_add(l176, 1)) {
			fRec183[l176] = 0.0f;
		}
		for (int l177 = 0; l177 < 2; l177 = faust_wrap_add(l177, 1)) {
			fRec184[l177] = 0.0f;
		}
		for (int l178 = 0; l178 < 2; l178 = faust_wrap_add(l178, 1)) {
			fRec185[l178] = 0.0f;
		}
		for (int l179 = 0; l179 < 2; l179 = faust_wrap_add(l179, 1)) {
			fRec186[l179] = 0.0f;
		}
		for (int l180 = 0; l180 < 2; l180 = faust_wrap_add(l180, 1)) {
			fRec187[l180] = 0.0f;
		}
		for (int l181 = 0; l181 < 2; l181 = faust_wrap_add(l181, 1)) {
			fRec188[l181] = 0.0f;
		}
		for (int l182 = 0; l182 < 2; l182 = faust_wrap_add(l182, 1)) {
			fRec189[l182] = 0.0f;
		}
		for (int l183 = 0; l183 < 2; l183 = faust_wrap_add(l183, 1)) {
			fRec190[l183] = 0.0f;
		}
		for (int l184 = 0; l184 < 2; l184 = faust_wrap_add(l184, 1)) {
			fRec191[l184] = 0.0f;
		}
		for (int l185 = 0; l185 < 2; l185 = faust_wrap_add(l185, 1)) {
			fRec192[l185] = 0.0f;
		}
		for (int l186 = 0; l186 < 2; l186 = faust_wrap_add(l186, 1)) {
			fRec193[l186] = 0.0f;
		}
		for (int l187 = 0; l187 < 2; l187 = faust_wrap_add(l187, 1)) {
			fRec194[l187] = 0.0f;
		}
		for (int l188 = 0; l188 < 2; l188 = faust_wrap_add(l188, 1)) {
			fRec195[l188] = 0.0f;
		}
		for (int l189 = 0; l189 < 2; l189 = faust_wrap_add(l189, 1)) {
			fRec196[l189] = 0.0f;
		}
		for (int l190 = 0; l190 < 2; l190 = faust_wrap_add(l190, 1)) {
			fRec197[l190] = 0.0f;
		}
		for (int l191 = 0; l191 < 2; l191 = faust_wrap_add(l191, 1)) {
			fRec198[l191] = 0.0f;
		}
		for (int l192 = 0; l192 < 2; l192 = faust_wrap_add(l192, 1)) {
			fRec199[l192] = 0.0f;
		}
		for (int l193 = 0; l193 < 2; l193 = faust_wrap_add(l193, 1)) {
			fRec5[l193] = 0.0f;
		}
		for (int l194 = 0; l194 < 2; l194 = faust_wrap_add(l194, 1)) {
			fRec6[l194] = 0.0f;
		}
		for (int l195 = 0; l195 < 2; l195 = faust_wrap_add(l195, 1)) {
			fRec200[l195] = 0.0f;
		}
		for (int l196 = 0; l196 < 2; l196 = faust_wrap_add(l196, 1)) {
			fRec201[l196] = 0.0f;
		}
		for (int l197 = 0; l197 < 2; l197 = faust_wrap_add(l197, 1)) {
			fRec202[l197] = 0.0f;
		}
		for (int l198 = 0; l198 < 2; l198 = faust_wrap_add(l198, 1)) {
			fRec3[l198] = 0.0f;
		}
		for (int l199 = 0; l199 < 2; l199 = faust_wrap_add(l199, 1)) {
			fRec4[l199] = 0.0f;
		}
		for (int l200 = 0; l200 < 2; l200 = faust_wrap_add(l200, 1)) {
			fRec203[l200] = 0.0f;
		}
		for (int l201 = 0; l201 < 2; l201 = faust_wrap_add(l201, 1)) {
			fRec204[l201] = 0.0f;
		}
		for (int l202 = 0; l202 < 2; l202 = faust_wrap_add(l202, 1)) {
			fRec2[l202] = 0.0f;
		}
		for (int l203 = 0; l203 < 2; l203 = faust_wrap_add(l203, 1)) {
			fRec0[l203] = 0.0f;
		}
		for (int l204 = 0; l204 < 2; l204 = faust_wrap_add(l204, 1)) {
			fRec1[l204] = 0.0f;
		}
		for (int l205 = 0; l205 < 2; l205 = faust_wrap_add(l205, 1)) {
			fRec205[l205] = 0.0f;
		}
		for (int l206 = 0; l206 < 2; l206 = faust_wrap_add(l206, 1)) {
			fRec206[l206] = 0.0f;
		}
		for (int l207 = 0; l207 < 2; l207 = faust_wrap_add(l207, 1)) {
			fRec207[l207] = 0.0f;
		}
		for (int l208 = 0; l208 < 2; l208 = faust_wrap_add(l208, 1)) {
			fRec208[l208] = 0.0f;
		}
		for (int l209 = 0; l209 < 2; l209 = faust_wrap_add(l209, 1)) {
			fRec209[l209] = 0.0f;
		}
		for (int l210 = 0; l210 < 2; l210 = faust_wrap_add(l210, 1)) {
			fVec0[l210] = 0.0f;
		}
		for (int l211 = 0; l211 < 2; l211 = faust_wrap_add(l211, 1)) {
			fRec210[l211] = 0.0f;
		}
		for (int l212 = 0; l212 < 2; l212 = faust_wrap_add(l212, 1)) {
			fRec219[l212] = 0.0f;
		}
		for (int l213 = 0; l213 < 2; l213 = faust_wrap_add(l213, 1)) {
			fRec220[l213] = 0.0f;
		}
		for (int l214 = 0; l214 < 2; l214 = faust_wrap_add(l214, 1)) {
			fRec221[l214] = 0.0f;
		}
		for (int l215 = 0; l215 < 2; l215 = faust_wrap_add(l215, 1)) {
			fRec222[l215] = 0.0f;
		}
		for (int l216 = 0; l216 < 2; l216 = faust_wrap_add(l216, 1)) {
			fRec223[l216] = 0.0f;
		}
		for (int l217 = 0; l217 < 2; l217 = faust_wrap_add(l217, 1)) {
			fRec224[l217] = 0.0f;
		}
		for (int l218 = 0; l218 < 2; l218 = faust_wrap_add(l218, 1)) {
			fRec225[l218] = 0.0f;
		}
		for (int l219 = 0; l219 < 2; l219 = faust_wrap_add(l219, 1)) {
			fRec226[l219] = 0.0f;
		}
		for (int l220 = 0; l220 < 2; l220 = faust_wrap_add(l220, 1)) {
			fRec227[l220] = 0.0f;
		}
		for (int l221 = 0; l221 < 2; l221 = faust_wrap_add(l221, 1)) {
			fRec228[l221] = 0.0f;
		}
		for (int l222 = 0; l222 < 2; l222 = faust_wrap_add(l222, 1)) {
			fRec229[l222] = 0.0f;
		}
		for (int l223 = 0; l223 < 2; l223 = faust_wrap_add(l223, 1)) {
			fRec230[l223] = 0.0f;
		}
		for (int l224 = 0; l224 < 2; l224 = faust_wrap_add(l224, 1)) {
			fRec231[l224] = 0.0f;
		}
		for (int l225 = 0; l225 < 2; l225 = faust_wrap_add(l225, 1)) {
			fRec232[l225] = 0.0f;
		}
		for (int l226 = 0; l226 < 2; l226 = faust_wrap_add(l226, 1)) {
			fRec233[l226] = 0.0f;
		}
		for (int l227 = 0; l227 < 2; l227 = faust_wrap_add(l227, 1)) {
			fRec234[l227] = 0.0f;
		}
		for (int l228 = 0; l228 < 2; l228 = faust_wrap_add(l228, 1)) {
			fRec235[l228] = 0.0f;
		}
		for (int l229 = 0; l229 < 2; l229 = faust_wrap_add(l229, 1)) {
			fRec236[l229] = 0.0f;
		}
		for (int l230 = 0; l230 < 2; l230 = faust_wrap_add(l230, 1)) {
			fRec237[l230] = 0.0f;
		}
		for (int l231 = 0; l231 < 2; l231 = faust_wrap_add(l231, 1)) {
			fRec238[l231] = 0.0f;
		}
		for (int l232 = 0; l232 < 2; l232 = faust_wrap_add(l232, 1)) {
			fRec239[l232] = 0.0f;
		}
		for (int l233 = 0; l233 < 2; l233 = faust_wrap_add(l233, 1)) {
			fRec240[l233] = 0.0f;
		}
		for (int l234 = 0; l234 < 2; l234 = faust_wrap_add(l234, 1)) {
			fRec241[l234] = 0.0f;
		}
		for (int l235 = 0; l235 < 2; l235 = faust_wrap_add(l235, 1)) {
			fRec242[l235] = 0.0f;
		}
		for (int l236 = 0; l236 < 2; l236 = faust_wrap_add(l236, 1)) {
			fRec243[l236] = 0.0f;
		}
		for (int l237 = 0; l237 < 2; l237 = faust_wrap_add(l237, 1)) {
			fRec244[l237] = 0.0f;
		}
		for (int l238 = 0; l238 < 2; l238 = faust_wrap_add(l238, 1)) {
			fRec245[l238] = 0.0f;
		}
		for (int l239 = 0; l239 < 2; l239 = faust_wrap_add(l239, 1)) {
			fRec246[l239] = 0.0f;
		}
		for (int l240 = 0; l240 < 2; l240 = faust_wrap_add(l240, 1)) {
			fRec247[l240] = 0.0f;
		}
		for (int l241 = 0; l241 < 2; l241 = faust_wrap_add(l241, 1)) {
			fRec248[l241] = 0.0f;
		}
		for (int l242 = 0; l242 < 2; l242 = faust_wrap_add(l242, 1)) {
			fRec249[l242] = 0.0f;
		}
		for (int l243 = 0; l243 < 2; l243 = faust_wrap_add(l243, 1)) {
			fRec250[l243] = 0.0f;
		}
		for (int l244 = 0; l244 < 2; l244 = faust_wrap_add(l244, 1)) {
			fRec251[l244] = 0.0f;
		}
		for (int l245 = 0; l245 < 2; l245 = faust_wrap_add(l245, 1)) {
			fRec252[l245] = 0.0f;
		}
		for (int l246 = 0; l246 < 2; l246 = faust_wrap_add(l246, 1)) {
			fRec253[l246] = 0.0f;
		}
		for (int l247 = 0; l247 < 2; l247 = faust_wrap_add(l247, 1)) {
			fRec254[l247] = 0.0f;
		}
		for (int l248 = 0; l248 < 2; l248 = faust_wrap_add(l248, 1)) {
			fRec255[l248] = 0.0f;
		}
		for (int l249 = 0; l249 < 2; l249 = faust_wrap_add(l249, 1)) {
			fRec256[l249] = 0.0f;
		}
		for (int l250 = 0; l250 < 2; l250 = faust_wrap_add(l250, 1)) {
			fRec257[l250] = 0.0f;
		}
		for (int l251 = 0; l251 < 2; l251 = faust_wrap_add(l251, 1)) {
			fRec258[l251] = 0.0f;
		}
		for (int l252 = 0; l252 < 2; l252 = faust_wrap_add(l252, 1)) {
			fRec259[l252] = 0.0f;
		}
		for (int l253 = 0; l253 < 2; l253 = faust_wrap_add(l253, 1)) {
			fRec260[l253] = 0.0f;
		}
		for (int l254 = 0; l254 < 2; l254 = faust_wrap_add(l254, 1)) {
			fRec261[l254] = 0.0f;
		}
		for (int l255 = 0; l255 < 2; l255 = faust_wrap_add(l255, 1)) {
			fRec262[l255] = 0.0f;
		}
		for (int l256 = 0; l256 < 2; l256 = faust_wrap_add(l256, 1)) {
			fRec263[l256] = 0.0f;
		}
		for (int l257 = 0; l257 < 2; l257 = faust_wrap_add(l257, 1)) {
			fRec264[l257] = 0.0f;
		}
		for (int l258 = 0; l258 < 2; l258 = faust_wrap_add(l258, 1)) {
			fRec265[l258] = 0.0f;
		}
		for (int l259 = 0; l259 < 2; l259 = faust_wrap_add(l259, 1)) {
			fRec266[l259] = 0.0f;
		}
		for (int l260 = 0; l260 < 2; l260 = faust_wrap_add(l260, 1)) {
			fRec267[l260] = 0.0f;
		}
		for (int l261 = 0; l261 < 2; l261 = faust_wrap_add(l261, 1)) {
			fRec268[l261] = 0.0f;
		}
		for (int l262 = 0; l262 < 2; l262 = faust_wrap_add(l262, 1)) {
			fRec269[l262] = 0.0f;
		}
		for (int l263 = 0; l263 < 2; l263 = faust_wrap_add(l263, 1)) {
			fRec270[l263] = 0.0f;
		}
		for (int l264 = 0; l264 < 2; l264 = faust_wrap_add(l264, 1)) {
			fRec271[l264] = 0.0f;
		}
		for (int l265 = 0; l265 < 2; l265 = faust_wrap_add(l265, 1)) {
			fRec272[l265] = 0.0f;
		}
		for (int l266 = 0; l266 < 2; l266 = faust_wrap_add(l266, 1)) {
			fRec273[l266] = 0.0f;
		}
		for (int l267 = 0; l267 < 2; l267 = faust_wrap_add(l267, 1)) {
			fRec274[l267] = 0.0f;
		}
		for (int l268 = 0; l268 < 2; l268 = faust_wrap_add(l268, 1)) {
			fRec275[l268] = 0.0f;
		}
		for (int l269 = 0; l269 < 2; l269 = faust_wrap_add(l269, 1)) {
			fRec276[l269] = 0.0f;
		}
		for (int l270 = 0; l270 < 2; l270 = faust_wrap_add(l270, 1)) {
			fRec277[l270] = 0.0f;
		}
		for (int l271 = 0; l271 < 2; l271 = faust_wrap_add(l271, 1)) {
			fRec278[l271] = 0.0f;
		}
		for (int l272 = 0; l272 < 2; l272 = faust_wrap_add(l272, 1)) {
			fRec279[l272] = 0.0f;
		}
		for (int l273 = 0; l273 < 2; l273 = faust_wrap_add(l273, 1)) {
			fRec280[l273] = 0.0f;
		}
		for (int l274 = 0; l274 < 2; l274 = faust_wrap_add(l274, 1)) {
			fRec281[l274] = 0.0f;
		}
		for (int l275 = 0; l275 < 2; l275 = faust_wrap_add(l275, 1)) {
			fRec282[l275] = 0.0f;
		}
		for (int l276 = 0; l276 < 2; l276 = faust_wrap_add(l276, 1)) {
			fRec283[l276] = 0.0f;
		}
		for (int l277 = 0; l277 < 2; l277 = faust_wrap_add(l277, 1)) {
			fRec284[l277] = 0.0f;
		}
		for (int l278 = 0; l278 < 2; l278 = faust_wrap_add(l278, 1)) {
			fRec285[l278] = 0.0f;
		}
		for (int l279 = 0; l279 < 2; l279 = faust_wrap_add(l279, 1)) {
			fRec286[l279] = 0.0f;
		}
		for (int l280 = 0; l280 < 2; l280 = faust_wrap_add(l280, 1)) {
			fRec287[l280] = 0.0f;
		}
		for (int l281 = 0; l281 < 2; l281 = faust_wrap_add(l281, 1)) {
			fRec288[l281] = 0.0f;
		}
		for (int l282 = 0; l282 < 2; l282 = faust_wrap_add(l282, 1)) {
			fRec289[l282] = 0.0f;
		}
		for (int l283 = 0; l283 < 2; l283 = faust_wrap_add(l283, 1)) {
			fRec290[l283] = 0.0f;
		}
		for (int l284 = 0; l284 < 2; l284 = faust_wrap_add(l284, 1)) {
			fRec291[l284] = 0.0f;
		}
		for (int l285 = 0; l285 < 2; l285 = faust_wrap_add(l285, 1)) {
			fRec292[l285] = 0.0f;
		}
		for (int l286 = 0; l286 < 2; l286 = faust_wrap_add(l286, 1)) {
			fRec293[l286] = 0.0f;
		}
		for (int l287 = 0; l287 < 2; l287 = faust_wrap_add(l287, 1)) {
			fRec294[l287] = 0.0f;
		}
		for (int l288 = 0; l288 < 2; l288 = faust_wrap_add(l288, 1)) {
			fRec295[l288] = 0.0f;
		}
		for (int l289 = 0; l289 < 2; l289 = faust_wrap_add(l289, 1)) {
			fRec296[l289] = 0.0f;
		}
		for (int l290 = 0; l290 < 2; l290 = faust_wrap_add(l290, 1)) {
			fRec297[l290] = 0.0f;
		}
		for (int l291 = 0; l291 < 2; l291 = faust_wrap_add(l291, 1)) {
			fRec298[l291] = 0.0f;
		}
		for (int l292 = 0; l292 < 2; l292 = faust_wrap_add(l292, 1)) {
			fRec299[l292] = 0.0f;
		}
		for (int l293 = 0; l293 < 2; l293 = faust_wrap_add(l293, 1)) {
			fRec300[l293] = 0.0f;
		}
		for (int l294 = 0; l294 < 2; l294 = faust_wrap_add(l294, 1)) {
			fRec301[l294] = 0.0f;
		}
		for (int l295 = 0; l295 < 2; l295 = faust_wrap_add(l295, 1)) {
			fRec302[l295] = 0.0f;
		}
		for (int l296 = 0; l296 < 2; l296 = faust_wrap_add(l296, 1)) {
			fRec303[l296] = 0.0f;
		}
		for (int l297 = 0; l297 < 2; l297 = faust_wrap_add(l297, 1)) {
			fRec304[l297] = 0.0f;
		}
		for (int l298 = 0; l298 < 2; l298 = faust_wrap_add(l298, 1)) {
			fRec305[l298] = 0.0f;
		}
		for (int l299 = 0; l299 < 2; l299 = faust_wrap_add(l299, 1)) {
			fRec306[l299] = 0.0f;
		}
		for (int l300 = 0; l300 < 2; l300 = faust_wrap_add(l300, 1)) {
			fRec307[l300] = 0.0f;
		}
		for (int l301 = 0; l301 < 2; l301 = faust_wrap_add(l301, 1)) {
			fRec308[l301] = 0.0f;
		}
		for (int l302 = 0; l302 < 2; l302 = faust_wrap_add(l302, 1)) {
			fRec309[l302] = 0.0f;
		}
		for (int l303 = 0; l303 < 2; l303 = faust_wrap_add(l303, 1)) {
			fRec310[l303] = 0.0f;
		}
		for (int l304 = 0; l304 < 2; l304 = faust_wrap_add(l304, 1)) {
			fRec311[l304] = 0.0f;
		}
		for (int l305 = 0; l305 < 2; l305 = faust_wrap_add(l305, 1)) {
			fRec312[l305] = 0.0f;
		}
		for (int l306 = 0; l306 < 2; l306 = faust_wrap_add(l306, 1)) {
			fRec313[l306] = 0.0f;
		}
		for (int l307 = 0; l307 < 2; l307 = faust_wrap_add(l307, 1)) {
			fRec314[l307] = 0.0f;
		}
		for (int l308 = 0; l308 < 2; l308 = faust_wrap_add(l308, 1)) {
			fRec315[l308] = 0.0f;
		}
		for (int l309 = 0; l309 < 2; l309 = faust_wrap_add(l309, 1)) {
			fRec316[l309] = 0.0f;
		}
		for (int l310 = 0; l310 < 2; l310 = faust_wrap_add(l310, 1)) {
			fRec317[l310] = 0.0f;
		}
		for (int l311 = 0; l311 < 2; l311 = faust_wrap_add(l311, 1)) {
			fRec318[l311] = 0.0f;
		}
		for (int l312 = 0; l312 < 2; l312 = faust_wrap_add(l312, 1)) {
			fRec319[l312] = 0.0f;
		}
		for (int l313 = 0; l313 < 2; l313 = faust_wrap_add(l313, 1)) {
			fRec320[l313] = 0.0f;
		}
		for (int l314 = 0; l314 < 2; l314 = faust_wrap_add(l314, 1)) {
			fRec321[l314] = 0.0f;
		}
		for (int l315 = 0; l315 < 2; l315 = faust_wrap_add(l315, 1)) {
			fRec322[l315] = 0.0f;
		}
		for (int l316 = 0; l316 < 2; l316 = faust_wrap_add(l316, 1)) {
			fRec323[l316] = 0.0f;
		}
		for (int l317 = 0; l317 < 2; l317 = faust_wrap_add(l317, 1)) {
			fRec324[l317] = 0.0f;
		}
		for (int l318 = 0; l318 < 2; l318 = faust_wrap_add(l318, 1)) {
			fRec325[l318] = 0.0f;
		}
		for (int l319 = 0; l319 < 2; l319 = faust_wrap_add(l319, 1)) {
			fRec326[l319] = 0.0f;
		}
		for (int l320 = 0; l320 < 2; l320 = faust_wrap_add(l320, 1)) {
			fRec327[l320] = 0.0f;
		}
		for (int l321 = 0; l321 < 2; l321 = faust_wrap_add(l321, 1)) {
			fRec328[l321] = 0.0f;
		}
		for (int l322 = 0; l322 < 2; l322 = faust_wrap_add(l322, 1)) {
			fRec329[l322] = 0.0f;
		}
		for (int l323 = 0; l323 < 2; l323 = faust_wrap_add(l323, 1)) {
			fRec330[l323] = 0.0f;
		}
		for (int l324 = 0; l324 < 2; l324 = faust_wrap_add(l324, 1)) {
			fRec331[l324] = 0.0f;
		}
		for (int l325 = 0; l325 < 2; l325 = faust_wrap_add(l325, 1)) {
			fRec332[l325] = 0.0f;
		}
		for (int l326 = 0; l326 < 2; l326 = faust_wrap_add(l326, 1)) {
			fRec333[l326] = 0.0f;
		}
		for (int l327 = 0; l327 < 2; l327 = faust_wrap_add(l327, 1)) {
			fRec334[l327] = 0.0f;
		}
		for (int l328 = 0; l328 < 2; l328 = faust_wrap_add(l328, 1)) {
			fRec335[l328] = 0.0f;
		}
		for (int l329 = 0; l329 < 2; l329 = faust_wrap_add(l329, 1)) {
			fRec336[l329] = 0.0f;
		}
		for (int l330 = 0; l330 < 2; l330 = faust_wrap_add(l330, 1)) {
			fRec337[l330] = 0.0f;
		}
		for (int l331 = 0; l331 < 2; l331 = faust_wrap_add(l331, 1)) {
			fRec338[l331] = 0.0f;
		}
		for (int l332 = 0; l332 < 2; l332 = faust_wrap_add(l332, 1)) {
			fRec339[l332] = 0.0f;
		}
		for (int l333 = 0; l333 < 2; l333 = faust_wrap_add(l333, 1)) {
			fRec340[l333] = 0.0f;
		}
		for (int l334 = 0; l334 < 2; l334 = faust_wrap_add(l334, 1)) {
			fRec341[l334] = 0.0f;
		}
		for (int l335 = 0; l335 < 2; l335 = faust_wrap_add(l335, 1)) {
			fRec342[l335] = 0.0f;
		}
		for (int l336 = 0; l336 < 2; l336 = faust_wrap_add(l336, 1)) {
			fRec343[l336] = 0.0f;
		}
		for (int l337 = 0; l337 < 2; l337 = faust_wrap_add(l337, 1)) {
			fRec344[l337] = 0.0f;
		}
		for (int l338 = 0; l338 < 2; l338 = faust_wrap_add(l338, 1)) {
			fRec345[l338] = 0.0f;
		}
		for (int l339 = 0; l339 < 2; l339 = faust_wrap_add(l339, 1)) {
			fRec346[l339] = 0.0f;
		}
		for (int l340 = 0; l340 < 2; l340 = faust_wrap_add(l340, 1)) {
			fRec347[l340] = 0.0f;
		}
		for (int l341 = 0; l341 < 2; l341 = faust_wrap_add(l341, 1)) {
			fRec348[l341] = 0.0f;
		}
		for (int l342 = 0; l342 < 2; l342 = faust_wrap_add(l342, 1)) {
			fRec349[l342] = 0.0f;
		}
		for (int l343 = 0; l343 < 2; l343 = faust_wrap_add(l343, 1)) {
			fRec350[l343] = 0.0f;
		}
		for (int l344 = 0; l344 < 2; l344 = faust_wrap_add(l344, 1)) {
			fRec351[l344] = 0.0f;
		}
		for (int l345 = 0; l345 < 2; l345 = faust_wrap_add(l345, 1)) {
			fRec352[l345] = 0.0f;
		}
		for (int l346 = 0; l346 < 2; l346 = faust_wrap_add(l346, 1)) {
			fRec353[l346] = 0.0f;
		}
		for (int l347 = 0; l347 < 2; l347 = faust_wrap_add(l347, 1)) {
			fRec354[l347] = 0.0f;
		}
		for (int l348 = 0; l348 < 2; l348 = faust_wrap_add(l348, 1)) {
			fRec355[l348] = 0.0f;
		}
		for (int l349 = 0; l349 < 2; l349 = faust_wrap_add(l349, 1)) {
			fRec356[l349] = 0.0f;
		}
		for (int l350 = 0; l350 < 2; l350 = faust_wrap_add(l350, 1)) {
			fRec357[l350] = 0.0f;
		}
		for (int l351 = 0; l351 < 2; l351 = faust_wrap_add(l351, 1)) {
			fRec358[l351] = 0.0f;
		}
		for (int l352 = 0; l352 < 2; l352 = faust_wrap_add(l352, 1)) {
			fRec359[l352] = 0.0f;
		}
		for (int l353 = 0; l353 < 2; l353 = faust_wrap_add(l353, 1)) {
			fRec360[l353] = 0.0f;
		}
		for (int l354 = 0; l354 < 2; l354 = faust_wrap_add(l354, 1)) {
			fRec361[l354] = 0.0f;
		}
		for (int l355 = 0; l355 < 2; l355 = faust_wrap_add(l355, 1)) {
			fRec362[l355] = 0.0f;
		}
		for (int l356 = 0; l356 < 2; l356 = faust_wrap_add(l356, 1)) {
			fRec363[l356] = 0.0f;
		}
		for (int l357 = 0; l357 < 2; l357 = faust_wrap_add(l357, 1)) {
			fRec364[l357] = 0.0f;
		}
		for (int l358 = 0; l358 < 2; l358 = faust_wrap_add(l358, 1)) {
			fRec365[l358] = 0.0f;
		}
		for (int l359 = 0; l359 < 2; l359 = faust_wrap_add(l359, 1)) {
			fRec366[l359] = 0.0f;
		}
		for (int l360 = 0; l360 < 2; l360 = faust_wrap_add(l360, 1)) {
			fRec367[l360] = 0.0f;
		}
		for (int l361 = 0; l361 < 2; l361 = faust_wrap_add(l361, 1)) {
			fRec368[l361] = 0.0f;
		}
		for (int l362 = 0; l362 < 2; l362 = faust_wrap_add(l362, 1)) {
			fRec369[l362] = 0.0f;
		}
		for (int l363 = 0; l363 < 2; l363 = faust_wrap_add(l363, 1)) {
			fRec370[l363] = 0.0f;
		}
		for (int l364 = 0; l364 < 2; l364 = faust_wrap_add(l364, 1)) {
			fRec371[l364] = 0.0f;
		}
		for (int l365 = 0; l365 < 2; l365 = faust_wrap_add(l365, 1)) {
			fRec372[l365] = 0.0f;
		}
		for (int l366 = 0; l366 < 2; l366 = faust_wrap_add(l366, 1)) {
			fRec373[l366] = 0.0f;
		}
		for (int l367 = 0; l367 < 2; l367 = faust_wrap_add(l367, 1)) {
			fRec374[l367] = 0.0f;
		}
		for (int l368 = 0; l368 < 2; l368 = faust_wrap_add(l368, 1)) {
			fRec375[l368] = 0.0f;
		}
		for (int l369 = 0; l369 < 2; l369 = faust_wrap_add(l369, 1)) {
			fRec376[l369] = 0.0f;
		}
		for (int l370 = 0; l370 < 2; l370 = faust_wrap_add(l370, 1)) {
			fRec377[l370] = 0.0f;
		}
		for (int l371 = 0; l371 < 2; l371 = faust_wrap_add(l371, 1)) {
			fRec378[l371] = 0.0f;
		}
		for (int l372 = 0; l372 < 2; l372 = faust_wrap_add(l372, 1)) {
			fRec379[l372] = 0.0f;
		}
		for (int l373 = 0; l373 < 2; l373 = faust_wrap_add(l373, 1)) {
			fRec380[l373] = 0.0f;
		}
		for (int l374 = 0; l374 < 2; l374 = faust_wrap_add(l374, 1)) {
			fRec381[l374] = 0.0f;
		}
		for (int l375 = 0; l375 < 2; l375 = faust_wrap_add(l375, 1)) {
			fRec382[l375] = 0.0f;
		}
		for (int l376 = 0; l376 < 2; l376 = faust_wrap_add(l376, 1)) {
			fRec383[l376] = 0.0f;
		}
		for (int l377 = 0; l377 < 2; l377 = faust_wrap_add(l377, 1)) {
			fRec384[l377] = 0.0f;
		}
		for (int l378 = 0; l378 < 2; l378 = faust_wrap_add(l378, 1)) {
			fRec385[l378] = 0.0f;
		}
		for (int l379 = 0; l379 < 2; l379 = faust_wrap_add(l379, 1)) {
			fRec386[l379] = 0.0f;
		}
		for (int l380 = 0; l380 < 2; l380 = faust_wrap_add(l380, 1)) {
			fRec387[l380] = 0.0f;
		}
		for (int l381 = 0; l381 < 2; l381 = faust_wrap_add(l381, 1)) {
			fRec388[l381] = 0.0f;
		}
		for (int l382 = 0; l382 < 2; l382 = faust_wrap_add(l382, 1)) {
			fRec389[l382] = 0.0f;
		}
		for (int l383 = 0; l383 < 2; l383 = faust_wrap_add(l383, 1)) {
			fRec390[l383] = 0.0f;
		}
		for (int l384 = 0; l384 < 2; l384 = faust_wrap_add(l384, 1)) {
			fRec391[l384] = 0.0f;
		}
		for (int l385 = 0; l385 < 2; l385 = faust_wrap_add(l385, 1)) {
			fRec392[l385] = 0.0f;
		}
		for (int l386 = 0; l386 < 2; l386 = faust_wrap_add(l386, 1)) {
			fRec393[l386] = 0.0f;
		}
		for (int l387 = 0; l387 < 2; l387 = faust_wrap_add(l387, 1)) {
			fRec394[l387] = 0.0f;
		}
		for (int l388 = 0; l388 < 2; l388 = faust_wrap_add(l388, 1)) {
			fRec395[l388] = 0.0f;
		}
		for (int l389 = 0; l389 < 2; l389 = faust_wrap_add(l389, 1)) {
			fRec396[l389] = 0.0f;
		}
		for (int l390 = 0; l390 < 2; l390 = faust_wrap_add(l390, 1)) {
			fRec397[l390] = 0.0f;
		}
		for (int l391 = 0; l391 < 2; l391 = faust_wrap_add(l391, 1)) {
			fRec398[l391] = 0.0f;
		}
		for (int l392 = 0; l392 < 2; l392 = faust_wrap_add(l392, 1)) {
			fRec399[l392] = 0.0f;
		}
		for (int l393 = 0; l393 < 2; l393 = faust_wrap_add(l393, 1)) {
			fRec400[l393] = 0.0f;
		}
		for (int l394 = 0; l394 < 2; l394 = faust_wrap_add(l394, 1)) {
			fRec401[l394] = 0.0f;
		}
		for (int l395 = 0; l395 < 2; l395 = faust_wrap_add(l395, 1)) {
			fRec402[l395] = 0.0f;
		}
		for (int l396 = 0; l396 < 2; l396 = faust_wrap_add(l396, 1)) {
			fRec403[l396] = 0.0f;
		}
		for (int l397 = 0; l397 < 2; l397 = faust_wrap_add(l397, 1)) {
			fRec404[l397] = 0.0f;
		}
		for (int l398 = 0; l398 < 2; l398 = faust_wrap_add(l398, 1)) {
			fRec405[l398] = 0.0f;
		}
		for (int l399 = 0; l399 < 2; l399 = faust_wrap_add(l399, 1)) {
			fRec406[l399] = 0.0f;
		}
		for (int l400 = 0; l400 < 2; l400 = faust_wrap_add(l400, 1)) {
			fRec407[l400] = 0.0f;
		}
		for (int l401 = 0; l401 < 2; l401 = faust_wrap_add(l401, 1)) {
			fRec408[l401] = 0.0f;
		}
		for (int l402 = 0; l402 < 2; l402 = faust_wrap_add(l402, 1)) {
			fRec409[l402] = 0.0f;
		}
		for (int l403 = 0; l403 < 2; l403 = faust_wrap_add(l403, 1)) {
			fRec410[l403] = 0.0f;
		}
		for (int l404 = 0; l404 < 2; l404 = faust_wrap_add(l404, 1)) {
			fRec411[l404] = 0.0f;
		}
		for (int l405 = 0; l405 < 2; l405 = faust_wrap_add(l405, 1)) {
			fRec217[l405] = 0.0f;
		}
		for (int l406 = 0; l406 < 2; l406 = faust_wrap_add(l406, 1)) {
			fRec218[l406] = 0.0f;
		}
		for (int l407 = 0; l407 < 2; l407 = faust_wrap_add(l407, 1)) {
			fRec412[l407] = 0.0f;
		}
		for (int l408 = 0; l408 < 2; l408 = faust_wrap_add(l408, 1)) {
			fRec413[l408] = 0.0f;
		}
		for (int l409 = 0; l409 < 2; l409 = faust_wrap_add(l409, 1)) {
			fRec414[l409] = 0.0f;
		}
		for (int l410 = 0; l410 < 2; l410 = faust_wrap_add(l410, 1)) {
			fRec215[l410] = 0.0f;
		}
		for (int l411 = 0; l411 < 2; l411 = faust_wrap_add(l411, 1)) {
			fRec216[l411] = 0.0f;
		}
		for (int l412 = 0; l412 < 2; l412 = faust_wrap_add(l412, 1)) {
			fRec415[l412] = 0.0f;
		}
		for (int l413 = 0; l413 < 2; l413 = faust_wrap_add(l413, 1)) {
			fRec416[l413] = 0.0f;
		}
		for (int l414 = 0; l414 < 2; l414 = faust_wrap_add(l414, 1)) {
			fRec214[l414] = 0.0f;
		}
		for (int l415 = 0; l415 < 2; l415 = faust_wrap_add(l415, 1)) {
			fRec212[l415] = 0.0f;
		}
		for (int l416 = 0; l416 < 2; l416 = faust_wrap_add(l416, 1)) {
			fRec213[l416] = 0.0f;
		}
		for (int l417 = 0; l417 < 2; l417 = faust_wrap_add(l417, 1)) {
			fRec417[l417] = 0.0f;
		}
		for (int l418 = 0; l418 < 2; l418 = faust_wrap_add(l418, 1)) {
			fRec418[l418] = 0.0f;
		}
		for (int l419 = 0; l419 < 2; l419 = faust_wrap_add(l419, 1)) {
			fRec419[l419] = 0.0f;
		}
		for (int l420 = 0; l420 < 2; l420 = faust_wrap_add(l420, 1)) {
			fRec420[l420] = 0.0f;
		}
		for (int l421 = 0; l421 < 2; l421 = faust_wrap_add(l421, 1)) {
			fRec421[l421] = 0.0f;
		}
		for (int l422 = 0; l422 < 2; l422 = faust_wrap_add(l422, 1)) {
			fVec1[l422] = 0.0f;
		}
		for (int l423 = 0; l423 < 2; l423 = faust_wrap_add(l423, 1)) {
			fRec422[l423] = 0.0f;
		}
		for (int l424 = 0; l424 < 2; l424 = faust_wrap_add(l424, 1)) {
			fRec211[l424] = 0.0f;
		}
		for (int l425 = 0; l425 < 2; l425 = faust_wrap_add(l425, 1)) {
			fVec2[l425] = 0.0f;
		}
		for (int l426 = 0; l426 < 2; l426 = faust_wrap_add(l426, 1)) {
			fRec423[l426] = 0.0f;
		}
		IOTA0 = 0;
		for (int l427 = 0; l427 < 1024; l427 = faust_wrap_add(l427, 1)) {
			fVec3[l427] = 0.0f;
		}
		for (int l428 = 0; l428 < 1024; l428 = faust_wrap_add(l428, 1)) {
			fVec4[l428] = 0.0f;
		}
		for (int l429 = 0; l429 < 2; l429 = faust_wrap_add(l429, 1)) {
			iRec425[l429] = 0;
		}
		for (int l430 = 0; l430 < 2; l430 = faust_wrap_add(l430, 1)) {
			fRec426[l430] = 0.0f;
		}
		for (int l431 = 0; l431 < 2; l431 = faust_wrap_add(l431, 1)) {
			fRec427[l431] = 0.0f;
		}
		for (int l432 = 0; l432 < 2; l432 = faust_wrap_add(l432, 1)) {
			fRec424[l432] = 0.0f;
		}
	}
	
	virtual void init(int sample_rate) {
		classInit(sample_rate);
		instanceInit(sample_rate);
	}
	
	virtual void instanceInit(int sample_rate) {
		instanceConstants(sample_rate);
		instanceResetUserInterface();
		instanceClear();
	}
	
	virtual NothingFaustDsp* clone() {
		return new NothingFaustDsp(*this);
	}
	
	virtual int getSampleRate() {
		return fSampleRate;
	}
	
	virtual void buildUserInterface(UI* ui_interface) {
		ui_interface->openVerticalBox("Nothing Faust DSP");
		ui_interface->addCheckButton("band_0", &fCheckbox19);
		ui_interface->addCheckButton("band_1", &fCheckbox18);
		ui_interface->addCheckButton("band_10", &fCheckbox9);
		ui_interface->addCheckButton("band_11", &fCheckbox8);
		ui_interface->addCheckButton("band_12", &fCheckbox7);
		ui_interface->addCheckButton("band_13", &fCheckbox6);
		ui_interface->addCheckButton("band_14", &fCheckbox5);
		ui_interface->addCheckButton("band_15", &fCheckbox4);
		ui_interface->addCheckButton("band_2", &fCheckbox17);
		ui_interface->addCheckButton("band_3", &fCheckbox16);
		ui_interface->addCheckButton("band_4", &fCheckbox15);
		ui_interface->addCheckButton("band_5", &fCheckbox14);
		ui_interface->addCheckButton("band_6", &fCheckbox13);
		ui_interface->addCheckButton("band_7", &fCheckbox12);
		ui_interface->addCheckButton("band_8", &fCheckbox11);
		ui_interface->addCheckButton("band_9", &fCheckbox10);
		ui_interface->addHorizontalSlider("bass", &fHslider0, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addCheckButton("clarity", &fCheckbox2);
		ui_interface->addCheckButton("compressor", &fCheckbox1);
		ui_interface->addHorizontalSlider("compressor_ratio", &fHslider51, FAUSTFLOAT(2.0f), FAUSTFLOAT(1.0f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("compressor_threshold", &fHslider52, FAUSTFLOAT(-18.0f), FAUSTFLOAT(-6e+01f), FAUSTFLOAT(0.0f), FAUSTFLOAT(0.1f));
		ui_interface->addCheckButton("dynamic_bass", &fCheckbox20);
		ui_interface->addHorizontalSlider("freq_0", &fHslider46, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_1", &fHslider43, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_10", &fHslider16, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_11", &fHslider13, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_12", &fHslider10, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_13", &fHslider7, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_14", &fHslider4, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_15", &fHslider1, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_2", &fHslider40, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_3", &fHslider37, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_4", &fHslider34, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_5", &fHslider31, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_6", &fHslider28, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_7", &fHslider25, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_8", &fHslider22, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_9", &fHslider19, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("gain_0", &fHslider47, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_1", &fHslider44, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_10", &fHslider17, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_11", &fHslider14, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_12", &fHslider11, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_13", &fHslider8, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_14", &fHslider5, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_15", &fHslider2, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_2", &fHslider41, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_3", &fHslider38, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_4", &fHslider35, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_5", &fHslider32, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_6", &fHslider29, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_7", &fHslider26, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_8", &fHslider23, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_9", &fHslider20, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addCheckButton("limiter", &fCheckbox0);
		ui_interface->addCheckButton("loudness", &fCheckbox3);
		ui_interface->addHorizontalSlider("preamp", &fHslider49, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(6.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_0", &fHslider48, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_1", &fHslider45, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_10", &fHslider18, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_11", &fHslider15, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_12", &fHslider12, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_13", &fHslider9, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_14", &fHslider6, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_15", &fHslider3, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_2", &fHslider42, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_3", &fHslider39, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_4", &fHslider36, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_5", &fHslider33, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_6", &fHslider30, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_7", &fHslider27, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_8", &fHslider24, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_9", &fHslider21, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("stereo_width", &fHslider50, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(2.0f), FAUSTFLOAT(0.01f));
		ui_interface->addNumEntry("type_0", &fEntry15, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_1", &fEntry14, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_10", &fEntry5, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_11", &fEntry4, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_12", &fEntry3, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_13", &fEntry2, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_14", &fEntry1, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_15", &fEntry0, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_2", &fEntry13, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_3", &fEntry12, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_4", &fEntry11, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_5", &fEntry10, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_6", &fEntry9, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_7", &fEntry8, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_8", &fEntry7, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_9", &fEntry6, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->closeBox();
	}
	
	virtual void compute(int count, FAUSTFLOAT** RESTRICT inputs, FAUSTFLOAT** RESTRICT outputs) {
		FAUSTFLOAT* input0 = inputs[0];
		FAUSTFLOAT* input1 = inputs[1];
		FAUSTFLOAT* output0 = outputs[0];
		FAUSTFLOAT* output1 = outputs[1];
		int iSlow0 = static_cast<int>(1.0f - static_cast<float>(fCheckbox0));
		int iSlow1 = static_cast<int>(1.0f - static_cast<float>(fCheckbox1));
		int iSlow2 = static_cast<int>(1.0f - static_cast<float>(fCheckbox2));
		int iSlow3 = static_cast<int>(1.0f - static_cast<float>(fCheckbox3));
		float fSlow4 = static_cast<float>(fHslider0);
		int iSlow5 = fSlow4 < 0.001f;
		int iSlow6 = static_cast<int>(1.0f - static_cast<float>(fCheckbox4));
		int iSlow7 = static_cast<int>(static_cast<float>(fEntry0));
		int iSlow8 = iSlow7 >= 3;
		int iSlow9 = iSlow7 >= 2;
		int iSlow10 = iSlow7 >= 1;
		float fSlow11 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider1), fConst27));
		float fSlow12 = std::max<float>(0.001f, std::min<float>(fSlow11, fConst1));
		float fSlow13 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow12, 1.5676547f)));
		float fSlow14 = static_cast<float>(fHslider2);
		int iSlow15 = fSlow14 > 0.0f;
		float fSlow16 = std::max<float>(static_cast<float>(fHslider3), 0.1f);
		float fSlow17 = std::max<float>(fSlow11 / fSlow16, 1.0f);
		float fSlow18 = std::sin(fConst28 * fSlow12);
		float fSlow19 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow14)) * fSlow17 / fSlow18);
		float fSlow20 = fSlow17 / fSlow18;
		float fSlow21 = fConst28 * fSlow20;
		float fSlow22 = ((iSlow15) ? fSlow21 : fSlow19);
		float fSlow23 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow13 * (fSlow22 + fSlow13) + 1.0f));
		int iSlow24 = static_cast<int>(1.0f - static_cast<float>(fCheckbox5));
		int iSlow25 = static_cast<int>(static_cast<float>(fEntry1));
		int iSlow26 = iSlow25 >= 3;
		int iSlow27 = iSlow25 >= 2;
		int iSlow28 = iSlow25 >= 1;
		float fSlow29 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider4), fConst27));
		float fSlow30 = std::max<float>(0.001f, std::min<float>(fSlow29, fConst1));
		float fSlow31 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow30, 1.5676547f)));
		float fSlow32 = static_cast<float>(fHslider5);
		int iSlow33 = fSlow32 > 0.0f;
		float fSlow34 = std::max<float>(static_cast<float>(fHslider6), 0.1f);
		float fSlow35 = std::max<float>(fSlow29 / fSlow34, 1.0f);
		float fSlow36 = std::sin(fConst28 * fSlow30);
		float fSlow37 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow32)) * fSlow35 / fSlow36);
		float fSlow38 = fSlow35 / fSlow36;
		float fSlow39 = fConst28 * fSlow38;
		float fSlow40 = ((iSlow33) ? fSlow39 : fSlow37);
		float fSlow41 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow31 * (fSlow40 + fSlow31) + 1.0f));
		int iSlow42 = static_cast<int>(1.0f - static_cast<float>(fCheckbox6));
		int iSlow43 = static_cast<int>(static_cast<float>(fEntry2));
		int iSlow44 = iSlow43 >= 3;
		int iSlow45 = iSlow43 >= 2;
		int iSlow46 = iSlow43 >= 1;
		float fSlow47 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider7), fConst27));
		float fSlow48 = std::max<float>(0.001f, std::min<float>(fSlow47, fConst1));
		float fSlow49 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow48, 1.5676547f)));
		float fSlow50 = static_cast<float>(fHslider8);
		int iSlow51 = fSlow50 > 0.0f;
		float fSlow52 = std::max<float>(static_cast<float>(fHslider9), 0.1f);
		float fSlow53 = std::max<float>(fSlow47 / fSlow52, 1.0f);
		float fSlow54 = std::sin(fConst28 * fSlow48);
		float fSlow55 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow50)) * fSlow53 / fSlow54);
		float fSlow56 = fSlow53 / fSlow54;
		float fSlow57 = fConst28 * fSlow56;
		float fSlow58 = ((iSlow51) ? fSlow57 : fSlow55);
		float fSlow59 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow49 * (fSlow58 + fSlow49) + 1.0f));
		int iSlow60 = static_cast<int>(1.0f - static_cast<float>(fCheckbox7));
		int iSlow61 = static_cast<int>(static_cast<float>(fEntry3));
		int iSlow62 = iSlow61 >= 3;
		int iSlow63 = iSlow61 >= 2;
		int iSlow64 = iSlow61 >= 1;
		float fSlow65 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider10), fConst27));
		float fSlow66 = std::max<float>(0.001f, std::min<float>(fSlow65, fConst1));
		float fSlow67 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow66, 1.5676547f)));
		float fSlow68 = static_cast<float>(fHslider11);
		int iSlow69 = fSlow68 > 0.0f;
		float fSlow70 = std::max<float>(static_cast<float>(fHslider12), 0.1f);
		float fSlow71 = std::max<float>(fSlow65 / fSlow70, 1.0f);
		float fSlow72 = std::sin(fConst28 * fSlow66);
		float fSlow73 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow68)) * fSlow71 / fSlow72);
		float fSlow74 = fSlow71 / fSlow72;
		float fSlow75 = fConst28 * fSlow74;
		float fSlow76 = ((iSlow69) ? fSlow75 : fSlow73);
		float fSlow77 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow67 * (fSlow76 + fSlow67) + 1.0f));
		int iSlow78 = static_cast<int>(1.0f - static_cast<float>(fCheckbox8));
		int iSlow79 = static_cast<int>(static_cast<float>(fEntry4));
		int iSlow80 = iSlow79 >= 3;
		int iSlow81 = iSlow79 >= 2;
		int iSlow82 = iSlow79 >= 1;
		float fSlow83 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider13), fConst27));
		float fSlow84 = std::max<float>(0.001f, std::min<float>(fSlow83, fConst1));
		float fSlow85 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow84, 1.5676547f)));
		float fSlow86 = static_cast<float>(fHslider14);
		int iSlow87 = fSlow86 > 0.0f;
		float fSlow88 = std::max<float>(static_cast<float>(fHslider15), 0.1f);
		float fSlow89 = std::max<float>(fSlow83 / fSlow88, 1.0f);
		float fSlow90 = std::sin(fConst28 * fSlow84);
		float fSlow91 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow86)) * fSlow89 / fSlow90);
		float fSlow92 = fSlow89 / fSlow90;
		float fSlow93 = fConst28 * fSlow92;
		float fSlow94 = ((iSlow87) ? fSlow93 : fSlow91);
		float fSlow95 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow85 * (fSlow94 + fSlow85) + 1.0f));
		int iSlow96 = static_cast<int>(1.0f - static_cast<float>(fCheckbox9));
		int iSlow97 = static_cast<int>(static_cast<float>(fEntry5));
		int iSlow98 = iSlow97 >= 3;
		int iSlow99 = iSlow97 >= 2;
		int iSlow100 = iSlow97 >= 1;
		float fSlow101 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider16), fConst27));
		float fSlow102 = std::max<float>(0.001f, std::min<float>(fSlow101, fConst1));
		float fSlow103 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow102, 1.5676547f)));
		float fSlow104 = static_cast<float>(fHslider17);
		int iSlow105 = fSlow104 > 0.0f;
		float fSlow106 = std::max<float>(static_cast<float>(fHslider18), 0.1f);
		float fSlow107 = std::max<float>(fSlow101 / fSlow106, 1.0f);
		float fSlow108 = std::sin(fConst28 * fSlow102);
		float fSlow109 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow104)) * fSlow107 / fSlow108);
		float fSlow110 = fSlow107 / fSlow108;
		float fSlow111 = fConst28 * fSlow110;
		float fSlow112 = ((iSlow105) ? fSlow111 : fSlow109);
		float fSlow113 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow103 * (fSlow112 + fSlow103) + 1.0f));
		int iSlow114 = static_cast<int>(1.0f - static_cast<float>(fCheckbox10));
		int iSlow115 = static_cast<int>(static_cast<float>(fEntry6));
		int iSlow116 = iSlow115 >= 3;
		int iSlow117 = iSlow115 >= 2;
		int iSlow118 = iSlow115 >= 1;
		float fSlow119 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider19), fConst27));
		float fSlow120 = std::max<float>(0.001f, std::min<float>(fSlow119, fConst1));
		float fSlow121 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow120, 1.5676547f)));
		float fSlow122 = static_cast<float>(fHslider20);
		int iSlow123 = fSlow122 > 0.0f;
		float fSlow124 = std::max<float>(static_cast<float>(fHslider21), 0.1f);
		float fSlow125 = std::max<float>(fSlow119 / fSlow124, 1.0f);
		float fSlow126 = std::sin(fConst28 * fSlow120);
		float fSlow127 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow122)) * fSlow125 / fSlow126);
		float fSlow128 = fSlow125 / fSlow126;
		float fSlow129 = fConst28 * fSlow128;
		float fSlow130 = ((iSlow123) ? fSlow129 : fSlow127);
		float fSlow131 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow121 * (fSlow130 + fSlow121) + 1.0f));
		int iSlow132 = static_cast<int>(1.0f - static_cast<float>(fCheckbox11));
		int iSlow133 = static_cast<int>(static_cast<float>(fEntry7));
		int iSlow134 = iSlow133 >= 3;
		int iSlow135 = iSlow133 >= 2;
		int iSlow136 = iSlow133 >= 1;
		float fSlow137 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider22), fConst27));
		float fSlow138 = std::max<float>(0.001f, std::min<float>(fSlow137, fConst1));
		float fSlow139 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow138, 1.5676547f)));
		float fSlow140 = static_cast<float>(fHslider23);
		int iSlow141 = fSlow140 > 0.0f;
		float fSlow142 = std::max<float>(static_cast<float>(fHslider24), 0.1f);
		float fSlow143 = std::max<float>(fSlow137 / fSlow142, 1.0f);
		float fSlow144 = std::sin(fConst28 * fSlow138);
		float fSlow145 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow140)) * fSlow143 / fSlow144);
		float fSlow146 = fSlow143 / fSlow144;
		float fSlow147 = fConst28 * fSlow146;
		float fSlow148 = ((iSlow141) ? fSlow147 : fSlow145);
		float fSlow149 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow139 * (fSlow148 + fSlow139) + 1.0f));
		int iSlow150 = static_cast<int>(1.0f - static_cast<float>(fCheckbox12));
		int iSlow151 = static_cast<int>(static_cast<float>(fEntry8));
		int iSlow152 = iSlow151 >= 3;
		int iSlow153 = iSlow151 >= 2;
		int iSlow154 = iSlow151 >= 1;
		float fSlow155 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider25), fConst27));
		float fSlow156 = std::max<float>(0.001f, std::min<float>(fSlow155, fConst1));
		float fSlow157 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow156, 1.5676547f)));
		float fSlow158 = static_cast<float>(fHslider26);
		int iSlow159 = fSlow158 > 0.0f;
		float fSlow160 = std::max<float>(static_cast<float>(fHslider27), 0.1f);
		float fSlow161 = std::max<float>(fSlow155 / fSlow160, 1.0f);
		float fSlow162 = std::sin(fConst28 * fSlow156);
		float fSlow163 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow158)) * fSlow161 / fSlow162);
		float fSlow164 = fSlow161 / fSlow162;
		float fSlow165 = fConst28 * fSlow164;
		float fSlow166 = ((iSlow159) ? fSlow165 : fSlow163);
		float fSlow167 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow157 * (fSlow166 + fSlow157) + 1.0f));
		int iSlow168 = static_cast<int>(1.0f - static_cast<float>(fCheckbox13));
		int iSlow169 = static_cast<int>(static_cast<float>(fEntry9));
		int iSlow170 = iSlow169 >= 3;
		int iSlow171 = iSlow169 >= 2;
		int iSlow172 = iSlow169 >= 1;
		float fSlow173 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider28), fConst27));
		float fSlow174 = std::max<float>(0.001f, std::min<float>(fSlow173, fConst1));
		float fSlow175 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow174, 1.5676547f)));
		float fSlow176 = static_cast<float>(fHslider29);
		int iSlow177 = fSlow176 > 0.0f;
		float fSlow178 = std::max<float>(static_cast<float>(fHslider30), 0.1f);
		float fSlow179 = std::max<float>(fSlow173 / fSlow178, 1.0f);
		float fSlow180 = std::sin(fConst28 * fSlow174);
		float fSlow181 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow176)) * fSlow179 / fSlow180);
		float fSlow182 = fSlow179 / fSlow180;
		float fSlow183 = fConst28 * fSlow182;
		float fSlow184 = ((iSlow177) ? fSlow183 : fSlow181);
		float fSlow185 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow175 * (fSlow184 + fSlow175) + 1.0f));
		int iSlow186 = static_cast<int>(1.0f - static_cast<float>(fCheckbox14));
		int iSlow187 = static_cast<int>(static_cast<float>(fEntry10));
		int iSlow188 = iSlow187 >= 3;
		int iSlow189 = iSlow187 >= 2;
		int iSlow190 = iSlow187 >= 1;
		float fSlow191 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider31), fConst27));
		float fSlow192 = std::max<float>(0.001f, std::min<float>(fSlow191, fConst1));
		float fSlow193 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow192, 1.5676547f)));
		float fSlow194 = static_cast<float>(fHslider32);
		int iSlow195 = fSlow194 > 0.0f;
		float fSlow196 = std::max<float>(static_cast<float>(fHslider33), 0.1f);
		float fSlow197 = std::max<float>(fSlow191 / fSlow196, 1.0f);
		float fSlow198 = std::sin(fConst28 * fSlow192);
		float fSlow199 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow194)) * fSlow197 / fSlow198);
		float fSlow200 = fSlow197 / fSlow198;
		float fSlow201 = fConst28 * fSlow200;
		float fSlow202 = ((iSlow195) ? fSlow201 : fSlow199);
		float fSlow203 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow193 * (fSlow202 + fSlow193) + 1.0f));
		int iSlow204 = static_cast<int>(1.0f - static_cast<float>(fCheckbox15));
		int iSlow205 = static_cast<int>(static_cast<float>(fEntry11));
		int iSlow206 = iSlow205 >= 3;
		int iSlow207 = iSlow205 >= 2;
		int iSlow208 = iSlow205 >= 1;
		float fSlow209 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider34), fConst27));
		float fSlow210 = std::max<float>(0.001f, std::min<float>(fSlow209, fConst1));
		float fSlow211 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow210, 1.5676547f)));
		float fSlow212 = static_cast<float>(fHslider35);
		int iSlow213 = fSlow212 > 0.0f;
		float fSlow214 = std::max<float>(static_cast<float>(fHslider36), 0.1f);
		float fSlow215 = std::max<float>(fSlow209 / fSlow214, 1.0f);
		float fSlow216 = std::sin(fConst28 * fSlow210);
		float fSlow217 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow212)) * fSlow215 / fSlow216);
		float fSlow218 = fSlow215 / fSlow216;
		float fSlow219 = fConst28 * fSlow218;
		float fSlow220 = ((iSlow213) ? fSlow219 : fSlow217);
		float fSlow221 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow211 * (fSlow220 + fSlow211) + 1.0f));
		int iSlow222 = static_cast<int>(1.0f - static_cast<float>(fCheckbox16));
		int iSlow223 = static_cast<int>(static_cast<float>(fEntry12));
		int iSlow224 = iSlow223 >= 3;
		int iSlow225 = iSlow223 >= 2;
		int iSlow226 = iSlow223 >= 1;
		float fSlow227 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider37), fConst27));
		float fSlow228 = std::max<float>(0.001f, std::min<float>(fSlow227, fConst1));
		float fSlow229 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow228, 1.5676547f)));
		float fSlow230 = static_cast<float>(fHslider38);
		int iSlow231 = fSlow230 > 0.0f;
		float fSlow232 = std::max<float>(static_cast<float>(fHslider39), 0.1f);
		float fSlow233 = std::max<float>(fSlow227 / fSlow232, 1.0f);
		float fSlow234 = std::sin(fConst28 * fSlow228);
		float fSlow235 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow230)) * fSlow233 / fSlow234);
		float fSlow236 = fSlow233 / fSlow234;
		float fSlow237 = fConst28 * fSlow236;
		float fSlow238 = ((iSlow231) ? fSlow237 : fSlow235);
		float fSlow239 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow229 * (fSlow238 + fSlow229) + 1.0f));
		int iSlow240 = static_cast<int>(1.0f - static_cast<float>(fCheckbox17));
		int iSlow241 = static_cast<int>(static_cast<float>(fEntry13));
		int iSlow242 = iSlow241 >= 3;
		int iSlow243 = iSlow241 >= 2;
		int iSlow244 = iSlow241 >= 1;
		float fSlow245 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider40), fConst27));
		float fSlow246 = std::max<float>(0.001f, std::min<float>(fSlow245, fConst1));
		float fSlow247 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow246, 1.5676547f)));
		float fSlow248 = static_cast<float>(fHslider41);
		int iSlow249 = fSlow248 > 0.0f;
		float fSlow250 = std::max<float>(static_cast<float>(fHslider42), 0.1f);
		float fSlow251 = std::max<float>(fSlow245 / fSlow250, 1.0f);
		float fSlow252 = std::sin(fConst28 * fSlow246);
		float fSlow253 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow248)) * fSlow251 / fSlow252);
		float fSlow254 = fSlow251 / fSlow252;
		float fSlow255 = fConst28 * fSlow254;
		float fSlow256 = ((iSlow249) ? fSlow255 : fSlow253);
		float fSlow257 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow247 * (fSlow256 + fSlow247) + 1.0f));
		int iSlow258 = static_cast<int>(1.0f - static_cast<float>(fCheckbox18));
		int iSlow259 = static_cast<int>(static_cast<float>(fEntry14));
		int iSlow260 = iSlow259 >= 3;
		int iSlow261 = iSlow259 >= 2;
		int iSlow262 = iSlow259 >= 1;
		float fSlow263 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider43), fConst27));
		float fSlow264 = std::max<float>(0.001f, std::min<float>(fSlow263, fConst1));
		float fSlow265 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow264, 1.5676547f)));
		float fSlow266 = static_cast<float>(fHslider44);
		int iSlow267 = fSlow266 > 0.0f;
		float fSlow268 = std::max<float>(static_cast<float>(fHslider45), 0.1f);
		float fSlow269 = std::max<float>(fSlow263 / fSlow268, 1.0f);
		float fSlow270 = std::sin(fConst28 * fSlow264);
		float fSlow271 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow266)) * fSlow269 / fSlow270);
		float fSlow272 = fSlow269 / fSlow270;
		float fSlow273 = fConst28 * fSlow272;
		float fSlow274 = ((iSlow267) ? fSlow273 : fSlow271);
		float fSlow275 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow265 * (fSlow274 + fSlow265) + 1.0f));
		int iSlow276 = static_cast<int>(1.0f - static_cast<float>(fCheckbox19));
		int iSlow277 = static_cast<int>(static_cast<float>(fEntry15));
		int iSlow278 = iSlow277 >= 3;
		int iSlow279 = iSlow277 >= 2;
		int iSlow280 = iSlow277 >= 1;
		float fSlow281 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider46), fConst27));
		float fSlow282 = std::max<float>(0.001f, std::min<float>(fSlow281, fConst1));
		float fSlow283 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow282, 1.5676547f)));
		float fSlow284 = static_cast<float>(fHslider47);
		int iSlow285 = fSlow284 > 0.0f;
		float fSlow286 = std::max<float>(static_cast<float>(fHslider48), 0.1f);
		float fSlow287 = std::max<float>(fSlow281 / fSlow286, 1.0f);
		float fSlow288 = std::sin(fConst28 * fSlow282);
		float fSlow289 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow284)) * fSlow287 / fSlow288);
		float fSlow290 = fSlow287 / fSlow288;
		float fSlow291 = fConst28 * fSlow290;
		float fSlow292 = ((iSlow285) ? fSlow291 : fSlow289);
		float fSlow293 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow283 * (fSlow292 + fSlow283) + 1.0f));
		float fSlow294 = 0.5f * std::pow(1e+01f, 0.05f * static_cast<float>(fHslider49));
		float fSlow295 = static_cast<float>(fHslider50);
		float fSlow296 = std::max<float>(std::fabs(fSlow292), 1.0f);
		float fSlow297 = 1.0f / fSlow296;
		float fSlow298 = fSlow296 * fSlow283;
		float fSlow299 = fSlow298 * fSlow293;
		float fSlow300 = ((iSlow285) ? fSlow289 : fSlow291);
		float fSlow301 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow283 * (fSlow291 + fSlow283) + 1.0f));
		float fSlow302 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow281, 1.5676547f)));
		float fSlow303 = fSlow302 + 1.4142135f;
		float fSlow304 = fSlow302 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow302 * fSlow303 + 1.0f));
		float fSlow305 = 2.0f * fSlow304;
		float fSlow306 = 2.0f * fSlow302;
		float fSlow307 = std::max<float>(std::fabs(fSlow291), 1.0f);
		float fSlow308 = 1.0f / fSlow307;
		float fSlow309 = fSlow283 * fSlow307;
		float fSlow310 = fSlow309 * fSlow301;
		float fSlow311 = std::pow(1e+01f, 0.05f * fSlow284);
		float fSlow312 = -1.4142135f - fSlow302;
		int iSlow313 = iSlow277 >= 5;
		int iSlow314 = iSlow277 >= 4;
		float fSlow315 = 1.0f / fSlow286;
		float fSlow316 = std::max<float>(std::fabs(fSlow315), 1.0f);
		float fSlow317 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow316);
		float fSlow318 = fSlow316 * fSlow302;
		float fSlow319 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow302 * (fSlow315 + fSlow302) + 1.0f));
		float fSlow320 = fSlow318 * fSlow319;
		float fSlow321 = 1.0f / fSlow316;
		float fSlow322 = fConst29 * fSlow290;
		float fSlow323 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow283 * (fSlow283 + fSlow322) + 1.0f));
		float fSlow324 = std::max<float>(std::fabs(fSlow322), 1.0f);
		float fSlow325 = 1.0f / fSlow324;
		float fSlow326 = fSlow283 * fSlow324;
		float fSlow327 = fSlow326 * fSlow323;
		float fSlow328 = std::max<float>(std::fabs(fSlow274), 1.0f);
		float fSlow329 = 1.0f / fSlow328;
		float fSlow330 = fSlow328 * fSlow265;
		float fSlow331 = fSlow330 * fSlow275;
		float fSlow332 = ((iSlow267) ? fSlow271 : fSlow273);
		float fSlow333 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow265 * (fSlow273 + fSlow265) + 1.0f));
		float fSlow334 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow263, 1.5676547f)));
		float fSlow335 = -1.4142135f - fSlow334;
		float fSlow336 = fSlow334 + 1.4142135f;
		float fSlow337 = fSlow334 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow334 * fSlow336 + 1.0f));
		float fSlow338 = 2.0f * fSlow337;
		float fSlow339 = 2.0f * fSlow334;
		float fSlow340 = std::pow(1e+01f, 0.05f * fSlow266);
		float fSlow341 = std::max<float>(std::fabs(fSlow273), 1.0f);
		float fSlow342 = 1.0f / fSlow341;
		float fSlow343 = fSlow265 * fSlow341;
		float fSlow344 = fSlow343 * fSlow333;
		int iSlow345 = iSlow259 >= 5;
		int iSlow346 = iSlow259 >= 4;
		float fSlow347 = 1.0f / fSlow268;
		float fSlow348 = std::max<float>(std::fabs(fSlow347), 1.0f);
		float fSlow349 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow348);
		float fSlow350 = fSlow348 * fSlow334;
		float fSlow351 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow334 * (fSlow347 + fSlow334) + 1.0f));
		float fSlow352 = fSlow350 * fSlow351;
		float fSlow353 = 1.0f / fSlow348;
		float fSlow354 = fConst29 * fSlow272;
		float fSlow355 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow265 * (fSlow265 + fSlow354) + 1.0f));
		float fSlow356 = std::max<float>(std::fabs(fSlow354), 1.0f);
		float fSlow357 = 1.0f / fSlow356;
		float fSlow358 = fSlow265 * fSlow356;
		float fSlow359 = fSlow358 * fSlow355;
		float fSlow360 = std::max<float>(std::fabs(fSlow256), 1.0f);
		float fSlow361 = 1.0f / fSlow360;
		float fSlow362 = fSlow360 * fSlow247;
		float fSlow363 = fSlow362 * fSlow257;
		float fSlow364 = ((iSlow249) ? fSlow253 : fSlow255);
		float fSlow365 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow247 * (fSlow255 + fSlow247) + 1.0f));
		float fSlow366 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow245, 1.5676547f)));
		float fSlow367 = -1.4142135f - fSlow366;
		float fSlow368 = fSlow366 + 1.4142135f;
		float fSlow369 = fSlow366 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow366 * fSlow368 + 1.0f));
		float fSlow370 = 2.0f * fSlow369;
		float fSlow371 = 2.0f * fSlow366;
		float fSlow372 = std::pow(1e+01f, 0.05f * fSlow248);
		float fSlow373 = std::max<float>(std::fabs(fSlow255), 1.0f);
		float fSlow374 = 1.0f / fSlow373;
		float fSlow375 = fSlow247 * fSlow373;
		float fSlow376 = fSlow375 * fSlow365;
		int iSlow377 = iSlow241 >= 5;
		int iSlow378 = iSlow241 >= 4;
		float fSlow379 = 1.0f / fSlow250;
		float fSlow380 = std::max<float>(std::fabs(fSlow379), 1.0f);
		float fSlow381 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow380);
		float fSlow382 = fSlow380 * fSlow366;
		float fSlow383 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow366 * (fSlow379 + fSlow366) + 1.0f));
		float fSlow384 = fSlow382 * fSlow383;
		float fSlow385 = 1.0f / fSlow380;
		float fSlow386 = fConst29 * fSlow254;
		float fSlow387 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow247 * (fSlow247 + fSlow386) + 1.0f));
		float fSlow388 = std::max<float>(std::fabs(fSlow386), 1.0f);
		float fSlow389 = 1.0f / fSlow388;
		float fSlow390 = fSlow247 * fSlow388;
		float fSlow391 = fSlow390 * fSlow387;
		float fSlow392 = std::max<float>(std::fabs(fSlow238), 1.0f);
		float fSlow393 = 1.0f / fSlow392;
		float fSlow394 = fSlow392 * fSlow229;
		float fSlow395 = fSlow394 * fSlow239;
		float fSlow396 = ((iSlow231) ? fSlow235 : fSlow237);
		float fSlow397 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow229 * (fSlow237 + fSlow229) + 1.0f));
		float fSlow398 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow227, 1.5676547f)));
		float fSlow399 = -1.4142135f - fSlow398;
		float fSlow400 = fSlow398 + 1.4142135f;
		float fSlow401 = fSlow398 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow398 * fSlow400 + 1.0f));
		float fSlow402 = 2.0f * fSlow401;
		float fSlow403 = 2.0f * fSlow398;
		float fSlow404 = std::pow(1e+01f, 0.05f * fSlow230);
		float fSlow405 = std::max<float>(std::fabs(fSlow237), 1.0f);
		float fSlow406 = 1.0f / fSlow405;
		float fSlow407 = fSlow229 * fSlow405;
		float fSlow408 = fSlow407 * fSlow397;
		int iSlow409 = iSlow223 >= 5;
		int iSlow410 = iSlow223 >= 4;
		float fSlow411 = 1.0f / fSlow232;
		float fSlow412 = std::max<float>(std::fabs(fSlow411), 1.0f);
		float fSlow413 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow412);
		float fSlow414 = fSlow412 * fSlow398;
		float fSlow415 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow398 * (fSlow411 + fSlow398) + 1.0f));
		float fSlow416 = fSlow414 * fSlow415;
		float fSlow417 = 1.0f / fSlow412;
		float fSlow418 = fConst29 * fSlow236;
		float fSlow419 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow229 * (fSlow229 + fSlow418) + 1.0f));
		float fSlow420 = std::max<float>(std::fabs(fSlow418), 1.0f);
		float fSlow421 = 1.0f / fSlow420;
		float fSlow422 = fSlow229 * fSlow420;
		float fSlow423 = fSlow422 * fSlow419;
		float fSlow424 = std::max<float>(std::fabs(fSlow220), 1.0f);
		float fSlow425 = 1.0f / fSlow424;
		float fSlow426 = fSlow424 * fSlow211;
		float fSlow427 = fSlow426 * fSlow221;
		float fSlow428 = ((iSlow213) ? fSlow217 : fSlow219);
		float fSlow429 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow211 * (fSlow219 + fSlow211) + 1.0f));
		float fSlow430 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow209, 1.5676547f)));
		float fSlow431 = -1.4142135f - fSlow430;
		float fSlow432 = fSlow430 + 1.4142135f;
		float fSlow433 = fSlow430 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow430 * fSlow432 + 1.0f));
		float fSlow434 = 2.0f * fSlow433;
		float fSlow435 = 2.0f * fSlow430;
		float fSlow436 = std::pow(1e+01f, 0.05f * fSlow212);
		float fSlow437 = std::max<float>(std::fabs(fSlow219), 1.0f);
		float fSlow438 = 1.0f / fSlow437;
		float fSlow439 = fSlow211 * fSlow437;
		float fSlow440 = fSlow439 * fSlow429;
		int iSlow441 = iSlow205 >= 5;
		int iSlow442 = iSlow205 >= 4;
		float fSlow443 = 1.0f / fSlow214;
		float fSlow444 = std::max<float>(std::fabs(fSlow443), 1.0f);
		float fSlow445 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow444);
		float fSlow446 = fSlow444 * fSlow430;
		float fSlow447 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow430 * (fSlow443 + fSlow430) + 1.0f));
		float fSlow448 = fSlow446 * fSlow447;
		float fSlow449 = 1.0f / fSlow444;
		float fSlow450 = fConst29 * fSlow218;
		float fSlow451 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow211 * (fSlow211 + fSlow450) + 1.0f));
		float fSlow452 = std::max<float>(std::fabs(fSlow450), 1.0f);
		float fSlow453 = 1.0f / fSlow452;
		float fSlow454 = fSlow211 * fSlow452;
		float fSlow455 = fSlow454 * fSlow451;
		float fSlow456 = std::max<float>(std::fabs(fSlow202), 1.0f);
		float fSlow457 = 1.0f / fSlow456;
		float fSlow458 = fSlow456 * fSlow193;
		float fSlow459 = fSlow458 * fSlow203;
		float fSlow460 = ((iSlow195) ? fSlow199 : fSlow201);
		float fSlow461 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow193 * (fSlow201 + fSlow193) + 1.0f));
		float fSlow462 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow191, 1.5676547f)));
		float fSlow463 = -1.4142135f - fSlow462;
		float fSlow464 = fSlow462 + 1.4142135f;
		float fSlow465 = fSlow462 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow462 * fSlow464 + 1.0f));
		float fSlow466 = 2.0f * fSlow465;
		float fSlow467 = 2.0f * fSlow462;
		float fSlow468 = std::pow(1e+01f, 0.05f * fSlow194);
		float fSlow469 = std::max<float>(std::fabs(fSlow201), 1.0f);
		float fSlow470 = 1.0f / fSlow469;
		float fSlow471 = fSlow193 * fSlow469;
		float fSlow472 = fSlow471 * fSlow461;
		int iSlow473 = iSlow187 >= 5;
		int iSlow474 = iSlow187 >= 4;
		float fSlow475 = 1.0f / fSlow196;
		float fSlow476 = std::max<float>(std::fabs(fSlow475), 1.0f);
		float fSlow477 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow476);
		float fSlow478 = fSlow476 * fSlow462;
		float fSlow479 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow462 * (fSlow475 + fSlow462) + 1.0f));
		float fSlow480 = fSlow478 * fSlow479;
		float fSlow481 = 1.0f / fSlow476;
		float fSlow482 = fConst29 * fSlow200;
		float fSlow483 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow193 * (fSlow193 + fSlow482) + 1.0f));
		float fSlow484 = std::max<float>(std::fabs(fSlow482), 1.0f);
		float fSlow485 = 1.0f / fSlow484;
		float fSlow486 = fSlow193 * fSlow484;
		float fSlow487 = fSlow486 * fSlow483;
		float fSlow488 = std::max<float>(std::fabs(fSlow184), 1.0f);
		float fSlow489 = 1.0f / fSlow488;
		float fSlow490 = fSlow488 * fSlow175;
		float fSlow491 = fSlow490 * fSlow185;
		float fSlow492 = ((iSlow177) ? fSlow181 : fSlow183);
		float fSlow493 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow175 * (fSlow183 + fSlow175) + 1.0f));
		float fSlow494 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow173, 1.5676547f)));
		float fSlow495 = -1.4142135f - fSlow494;
		float fSlow496 = fSlow494 + 1.4142135f;
		float fSlow497 = fSlow494 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow494 * fSlow496 + 1.0f));
		float fSlow498 = 2.0f * fSlow497;
		float fSlow499 = 2.0f * fSlow494;
		float fSlow500 = std::pow(1e+01f, 0.05f * fSlow176);
		float fSlow501 = std::max<float>(std::fabs(fSlow183), 1.0f);
		float fSlow502 = 1.0f / fSlow501;
		float fSlow503 = fSlow175 * fSlow501;
		float fSlow504 = fSlow503 * fSlow493;
		int iSlow505 = iSlow169 >= 5;
		int iSlow506 = iSlow169 >= 4;
		float fSlow507 = 1.0f / fSlow178;
		float fSlow508 = std::max<float>(std::fabs(fSlow507), 1.0f);
		float fSlow509 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow508);
		float fSlow510 = fSlow508 * fSlow494;
		float fSlow511 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow494 * (fSlow507 + fSlow494) + 1.0f));
		float fSlow512 = fSlow510 * fSlow511;
		float fSlow513 = 1.0f / fSlow508;
		float fSlow514 = fConst29 * fSlow182;
		float fSlow515 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow175 * (fSlow175 + fSlow514) + 1.0f));
		float fSlow516 = std::max<float>(std::fabs(fSlow514), 1.0f);
		float fSlow517 = 1.0f / fSlow516;
		float fSlow518 = fSlow175 * fSlow516;
		float fSlow519 = fSlow518 * fSlow515;
		float fSlow520 = std::max<float>(std::fabs(fSlow166), 1.0f);
		float fSlow521 = 1.0f / fSlow520;
		float fSlow522 = fSlow520 * fSlow157;
		float fSlow523 = fSlow522 * fSlow167;
		float fSlow524 = ((iSlow159) ? fSlow163 : fSlow165);
		float fSlow525 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow157 * (fSlow165 + fSlow157) + 1.0f));
		float fSlow526 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow155, 1.5676547f)));
		float fSlow527 = -1.4142135f - fSlow526;
		float fSlow528 = fSlow526 + 1.4142135f;
		float fSlow529 = fSlow526 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow526 * fSlow528 + 1.0f));
		float fSlow530 = 2.0f * fSlow529;
		float fSlow531 = 2.0f * fSlow526;
		float fSlow532 = std::pow(1e+01f, 0.05f * fSlow158);
		float fSlow533 = std::max<float>(std::fabs(fSlow165), 1.0f);
		float fSlow534 = 1.0f / fSlow533;
		float fSlow535 = fSlow157 * fSlow533;
		float fSlow536 = fSlow535 * fSlow525;
		int iSlow537 = iSlow151 >= 5;
		int iSlow538 = iSlow151 >= 4;
		float fSlow539 = 1.0f / fSlow160;
		float fSlow540 = std::max<float>(std::fabs(fSlow539), 1.0f);
		float fSlow541 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow540);
		float fSlow542 = fSlow540 * fSlow526;
		float fSlow543 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow526 * (fSlow539 + fSlow526) + 1.0f));
		float fSlow544 = fSlow542 * fSlow543;
		float fSlow545 = 1.0f / fSlow540;
		float fSlow546 = fConst29 * fSlow164;
		float fSlow547 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow157 * (fSlow157 + fSlow546) + 1.0f));
		float fSlow548 = std::max<float>(std::fabs(fSlow546), 1.0f);
		float fSlow549 = 1.0f / fSlow548;
		float fSlow550 = fSlow157 * fSlow548;
		float fSlow551 = fSlow550 * fSlow547;
		float fSlow552 = std::max<float>(std::fabs(fSlow148), 1.0f);
		float fSlow553 = 1.0f / fSlow552;
		float fSlow554 = fSlow552 * fSlow139;
		float fSlow555 = fSlow554 * fSlow149;
		float fSlow556 = ((iSlow141) ? fSlow145 : fSlow147);
		float fSlow557 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow139 * (fSlow147 + fSlow139) + 1.0f));
		float fSlow558 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow137, 1.5676547f)));
		float fSlow559 = -1.4142135f - fSlow558;
		float fSlow560 = fSlow558 + 1.4142135f;
		float fSlow561 = fSlow558 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow558 * fSlow560 + 1.0f));
		float fSlow562 = 2.0f * fSlow561;
		float fSlow563 = 2.0f * fSlow558;
		float fSlow564 = std::pow(1e+01f, 0.05f * fSlow140);
		float fSlow565 = std::max<float>(std::fabs(fSlow147), 1.0f);
		float fSlow566 = 1.0f / fSlow565;
		float fSlow567 = fSlow139 * fSlow565;
		float fSlow568 = fSlow567 * fSlow557;
		int iSlow569 = iSlow133 >= 5;
		int iSlow570 = iSlow133 >= 4;
		float fSlow571 = 1.0f / fSlow142;
		float fSlow572 = std::max<float>(std::fabs(fSlow571), 1.0f);
		float fSlow573 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow572);
		float fSlow574 = fSlow572 * fSlow558;
		float fSlow575 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow558 * (fSlow571 + fSlow558) + 1.0f));
		float fSlow576 = fSlow574 * fSlow575;
		float fSlow577 = 1.0f / fSlow572;
		float fSlow578 = fConst29 * fSlow146;
		float fSlow579 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow139 * (fSlow139 + fSlow578) + 1.0f));
		float fSlow580 = std::max<float>(std::fabs(fSlow578), 1.0f);
		float fSlow581 = 1.0f / fSlow580;
		float fSlow582 = fSlow139 * fSlow580;
		float fSlow583 = fSlow582 * fSlow579;
		float fSlow584 = std::max<float>(std::fabs(fSlow130), 1.0f);
		float fSlow585 = 1.0f / fSlow584;
		float fSlow586 = fSlow584 * fSlow121;
		float fSlow587 = fSlow586 * fSlow131;
		float fSlow588 = ((iSlow123) ? fSlow127 : fSlow129);
		float fSlow589 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow121 * (fSlow129 + fSlow121) + 1.0f));
		float fSlow590 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow119, 1.5676547f)));
		float fSlow591 = -1.4142135f - fSlow590;
		float fSlow592 = fSlow590 + 1.4142135f;
		float fSlow593 = fSlow590 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow590 * fSlow592 + 1.0f));
		float fSlow594 = 2.0f * fSlow593;
		float fSlow595 = 2.0f * fSlow590;
		float fSlow596 = std::pow(1e+01f, 0.05f * fSlow122);
		float fSlow597 = std::max<float>(std::fabs(fSlow129), 1.0f);
		float fSlow598 = 1.0f / fSlow597;
		float fSlow599 = fSlow121 * fSlow597;
		float fSlow600 = fSlow599 * fSlow589;
		int iSlow601 = iSlow115 >= 5;
		int iSlow602 = iSlow115 >= 4;
		float fSlow603 = 1.0f / fSlow124;
		float fSlow604 = std::max<float>(std::fabs(fSlow603), 1.0f);
		float fSlow605 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow604);
		float fSlow606 = fSlow604 * fSlow590;
		float fSlow607 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow590 * (fSlow603 + fSlow590) + 1.0f));
		float fSlow608 = fSlow606 * fSlow607;
		float fSlow609 = 1.0f / fSlow604;
		float fSlow610 = fConst29 * fSlow128;
		float fSlow611 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow121 * (fSlow121 + fSlow610) + 1.0f));
		float fSlow612 = std::max<float>(std::fabs(fSlow610), 1.0f);
		float fSlow613 = 1.0f / fSlow612;
		float fSlow614 = fSlow121 * fSlow612;
		float fSlow615 = fSlow614 * fSlow611;
		float fSlow616 = std::max<float>(std::fabs(fSlow112), 1.0f);
		float fSlow617 = 1.0f / fSlow616;
		float fSlow618 = fSlow616 * fSlow103;
		float fSlow619 = fSlow618 * fSlow113;
		float fSlow620 = ((iSlow105) ? fSlow109 : fSlow111);
		float fSlow621 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow103 * (fSlow111 + fSlow103) + 1.0f));
		float fSlow622 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow101, 1.5676547f)));
		float fSlow623 = -1.4142135f - fSlow622;
		float fSlow624 = fSlow622 + 1.4142135f;
		float fSlow625 = fSlow622 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow622 * fSlow624 + 1.0f));
		float fSlow626 = 2.0f * fSlow625;
		float fSlow627 = 2.0f * fSlow622;
		float fSlow628 = std::pow(1e+01f, 0.05f * fSlow104);
		float fSlow629 = std::max<float>(std::fabs(fSlow111), 1.0f);
		float fSlow630 = 1.0f / fSlow629;
		float fSlow631 = fSlow103 * fSlow629;
		float fSlow632 = fSlow631 * fSlow621;
		int iSlow633 = iSlow97 >= 5;
		int iSlow634 = iSlow97 >= 4;
		float fSlow635 = 1.0f / fSlow106;
		float fSlow636 = std::max<float>(std::fabs(fSlow635), 1.0f);
		float fSlow637 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow636);
		float fSlow638 = fSlow636 * fSlow622;
		float fSlow639 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow622 * (fSlow635 + fSlow622) + 1.0f));
		float fSlow640 = fSlow638 * fSlow639;
		float fSlow641 = 1.0f / fSlow636;
		float fSlow642 = fConst29 * fSlow110;
		float fSlow643 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow103 * (fSlow103 + fSlow642) + 1.0f));
		float fSlow644 = std::max<float>(std::fabs(fSlow642), 1.0f);
		float fSlow645 = 1.0f / fSlow644;
		float fSlow646 = fSlow103 * fSlow644;
		float fSlow647 = fSlow646 * fSlow643;
		float fSlow648 = std::max<float>(std::fabs(fSlow94), 1.0f);
		float fSlow649 = 1.0f / fSlow648;
		float fSlow650 = fSlow648 * fSlow85;
		float fSlow651 = fSlow650 * fSlow95;
		float fSlow652 = ((iSlow87) ? fSlow91 : fSlow93);
		float fSlow653 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow85 * (fSlow93 + fSlow85) + 1.0f));
		float fSlow654 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow83, 1.5676547f)));
		float fSlow655 = -1.4142135f - fSlow654;
		float fSlow656 = fSlow654 + 1.4142135f;
		float fSlow657 = fSlow654 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow654 * fSlow656 + 1.0f));
		float fSlow658 = 2.0f * fSlow657;
		float fSlow659 = 2.0f * fSlow654;
		float fSlow660 = std::pow(1e+01f, 0.05f * fSlow86);
		float fSlow661 = std::max<float>(std::fabs(fSlow93), 1.0f);
		float fSlow662 = 1.0f / fSlow661;
		float fSlow663 = fSlow85 * fSlow661;
		float fSlow664 = fSlow663 * fSlow653;
		int iSlow665 = iSlow79 >= 5;
		int iSlow666 = iSlow79 >= 4;
		float fSlow667 = 1.0f / fSlow88;
		float fSlow668 = std::max<float>(std::fabs(fSlow667), 1.0f);
		float fSlow669 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow668);
		float fSlow670 = fSlow668 * fSlow654;
		float fSlow671 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow654 * (fSlow667 + fSlow654) + 1.0f));
		float fSlow672 = fSlow670 * fSlow671;
		float fSlow673 = 1.0f / fSlow668;
		float fSlow674 = fConst29 * fSlow92;
		float fSlow675 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow85 * (fSlow85 + fSlow674) + 1.0f));
		float fSlow676 = std::max<float>(std::fabs(fSlow674), 1.0f);
		float fSlow677 = 1.0f / fSlow676;
		float fSlow678 = fSlow85 * fSlow676;
		float fSlow679 = fSlow678 * fSlow675;
		float fSlow680 = std::max<float>(std::fabs(fSlow76), 1.0f);
		float fSlow681 = 1.0f / fSlow680;
		float fSlow682 = fSlow680 * fSlow67;
		float fSlow683 = fSlow682 * fSlow77;
		float fSlow684 = ((iSlow69) ? fSlow73 : fSlow75);
		float fSlow685 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow67 * (fSlow75 + fSlow67) + 1.0f));
		float fSlow686 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow65, 1.5676547f)));
		float fSlow687 = -1.4142135f - fSlow686;
		float fSlow688 = fSlow686 + 1.4142135f;
		float fSlow689 = fSlow686 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow686 * fSlow688 + 1.0f));
		float fSlow690 = 2.0f * fSlow689;
		float fSlow691 = 2.0f * fSlow686;
		float fSlow692 = std::pow(1e+01f, 0.05f * fSlow68);
		float fSlow693 = std::max<float>(std::fabs(fSlow75), 1.0f);
		float fSlow694 = 1.0f / fSlow693;
		float fSlow695 = fSlow67 * fSlow693;
		float fSlow696 = fSlow695 * fSlow685;
		int iSlow697 = iSlow61 >= 5;
		int iSlow698 = iSlow61 >= 4;
		float fSlow699 = 1.0f / fSlow70;
		float fSlow700 = std::max<float>(std::fabs(fSlow699), 1.0f);
		float fSlow701 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow700);
		float fSlow702 = fSlow700 * fSlow686;
		float fSlow703 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow686 * (fSlow699 + fSlow686) + 1.0f));
		float fSlow704 = fSlow702 * fSlow703;
		float fSlow705 = 1.0f / fSlow700;
		float fSlow706 = fConst29 * fSlow74;
		float fSlow707 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow67 * (fSlow67 + fSlow706) + 1.0f));
		float fSlow708 = std::max<float>(std::fabs(fSlow706), 1.0f);
		float fSlow709 = 1.0f / fSlow708;
		float fSlow710 = fSlow67 * fSlow708;
		float fSlow711 = fSlow710 * fSlow707;
		float fSlow712 = std::max<float>(std::fabs(fSlow58), 1.0f);
		float fSlow713 = 1.0f / fSlow712;
		float fSlow714 = fSlow712 * fSlow49;
		float fSlow715 = fSlow714 * fSlow59;
		float fSlow716 = ((iSlow51) ? fSlow55 : fSlow57);
		float fSlow717 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow49 * (fSlow57 + fSlow49) + 1.0f));
		float fSlow718 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow47, 1.5676547f)));
		float fSlow719 = -1.4142135f - fSlow718;
		float fSlow720 = fSlow718 + 1.4142135f;
		float fSlow721 = fSlow718 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow718 * fSlow720 + 1.0f));
		float fSlow722 = 2.0f * fSlow721;
		float fSlow723 = 2.0f * fSlow718;
		float fSlow724 = std::pow(1e+01f, 0.05f * fSlow50);
		float fSlow725 = std::max<float>(std::fabs(fSlow57), 1.0f);
		float fSlow726 = 1.0f / fSlow725;
		float fSlow727 = fSlow49 * fSlow725;
		float fSlow728 = fSlow727 * fSlow717;
		int iSlow729 = iSlow43 >= 5;
		int iSlow730 = iSlow43 >= 4;
		float fSlow731 = 1.0f / fSlow52;
		float fSlow732 = std::max<float>(std::fabs(fSlow731), 1.0f);
		float fSlow733 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow732);
		float fSlow734 = fSlow732 * fSlow718;
		float fSlow735 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow718 * (fSlow731 + fSlow718) + 1.0f));
		float fSlow736 = fSlow734 * fSlow735;
		float fSlow737 = 1.0f / fSlow732;
		float fSlow738 = fConst29 * fSlow56;
		float fSlow739 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow49 * (fSlow49 + fSlow738) + 1.0f));
		float fSlow740 = std::max<float>(std::fabs(fSlow738), 1.0f);
		float fSlow741 = 1.0f / fSlow740;
		float fSlow742 = fSlow49 * fSlow740;
		float fSlow743 = fSlow742 * fSlow739;
		float fSlow744 = std::max<float>(std::fabs(fSlow40), 1.0f);
		float fSlow745 = 1.0f / fSlow744;
		float fSlow746 = fSlow744 * fSlow31;
		float fSlow747 = fSlow746 * fSlow41;
		float fSlow748 = ((iSlow33) ? fSlow37 : fSlow39);
		float fSlow749 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow31 * (fSlow39 + fSlow31) + 1.0f));
		float fSlow750 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow29, 1.5676547f)));
		float fSlow751 = -1.4142135f - fSlow750;
		float fSlow752 = fSlow750 + 1.4142135f;
		float fSlow753 = fSlow750 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow750 * fSlow752 + 1.0f));
		float fSlow754 = 2.0f * fSlow753;
		float fSlow755 = 2.0f * fSlow750;
		float fSlow756 = std::pow(1e+01f, 0.05f * fSlow32);
		float fSlow757 = std::max<float>(std::fabs(fSlow39), 1.0f);
		float fSlow758 = 1.0f / fSlow757;
		float fSlow759 = fSlow31 * fSlow757;
		float fSlow760 = fSlow759 * fSlow749;
		int iSlow761 = iSlow25 >= 5;
		int iSlow762 = iSlow25 >= 4;
		float fSlow763 = 1.0f / fSlow34;
		float fSlow764 = std::max<float>(std::fabs(fSlow763), 1.0f);
		float fSlow765 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow764);
		float fSlow766 = fSlow764 * fSlow750;
		float fSlow767 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow750 * (fSlow763 + fSlow750) + 1.0f));
		float fSlow768 = fSlow766 * fSlow767;
		float fSlow769 = 1.0f / fSlow764;
		float fSlow770 = fConst29 * fSlow38;
		float fSlow771 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow31 * (fSlow31 + fSlow770) + 1.0f));
		float fSlow772 = std::max<float>(std::fabs(fSlow770), 1.0f);
		float fSlow773 = 1.0f / fSlow772;
		float fSlow774 = fSlow31 * fSlow772;
		float fSlow775 = fSlow774 * fSlow771;
		float fSlow776 = std::max<float>(std::fabs(fSlow22), 1.0f);
		float fSlow777 = 1.0f / fSlow776;
		float fSlow778 = fSlow776 * fSlow13;
		float fSlow779 = fSlow778 * fSlow23;
		float fSlow780 = ((iSlow15) ? fSlow19 : fSlow21);
		float fSlow781 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow13 * (fSlow21 + fSlow13) + 1.0f));
		float fSlow782 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow11, 1.5676547f)));
		float fSlow783 = -1.4142135f - fSlow782;
		float fSlow784 = fSlow782 + 1.4142135f;
		float fSlow785 = fSlow782 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow782 * fSlow784 + 1.0f));
		float fSlow786 = 2.0f * fSlow785;
		float fSlow787 = 2.0f * fSlow782;
		float fSlow788 = std::pow(1e+01f, 0.05f * fSlow14);
		float fSlow789 = std::max<float>(std::fabs(fSlow21), 1.0f);
		float fSlow790 = 1.0f / fSlow789;
		float fSlow791 = fSlow13 * fSlow789;
		float fSlow792 = fSlow791 * fSlow781;
		int iSlow793 = iSlow7 >= 5;
		int iSlow794 = iSlow7 >= 4;
		float fSlow795 = 1.0f / fSlow16;
		float fSlow796 = std::max<float>(std::fabs(fSlow795), 1.0f);
		float fSlow797 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow796);
		float fSlow798 = fSlow796 * fSlow782;
		float fSlow799 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow782 * (fSlow795 + fSlow782) + 1.0f));
		float fSlow800 = fSlow798 * fSlow799;
		float fSlow801 = 1.0f / fSlow796;
		float fSlow802 = fConst29 * fSlow20;
		float fSlow803 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow13 * (fSlow13 + fSlow802) + 1.0f));
		float fSlow804 = std::max<float>(std::fabs(fSlow802), 1.0f);
		float fSlow805 = 1.0f / fSlow804;
		float fSlow806 = fSlow13 * fSlow804;
		float fSlow807 = fSlow806 * fSlow803;
		float fSlow808 = std::pow(1e+01f, 0.05f * fSlow4);
		float fSlow809 = 2.0f * static_cast<float>(fCheckbox20);
		float fSlow810 = 1.0f / std::max<float>(1.1920929e-07f, static_cast<float>(fHslider51)) + -1.0f;
		float fSlow811 = static_cast<float>(fHslider52);
		for (int i0 = 0; i0 < count; i0 = faust_wrap_add(i0, 1)) {
			float fTemp0 = static_cast<float>(input0[i0]);
			float fTemp1 = static_cast<float>(input1[i0]);
			float fTemp2 = fTemp0 + fTemp1;
			float fTemp3 = fSlow295 * (fTemp0 - fTemp1);
			float fTemp4 = fSlow294 * (fTemp2 + fTemp3);
			float fTemp5 = fTemp4 - fSlow297 * (fSlow292 * fRec7[1] + fSlow297 * (fSlow298 * fRec7[1] + fRec8[1]));
			float fTemp6 = fRec7[1] + fSlow299 * fTemp5;
			fRec7[0] = 2.0f * fTemp6 - fRec7[1];
			float fTemp7 = fRec8[1] + fSlow298 * fTemp6;
			fRec8[0] = 2.0f * fTemp7 - fRec8[1];
			float fTemp8 = fTemp4 - (fSlow303 * fRec9[1] + fRec10[1]);
			fRec9[0] = fRec9[1] + fSlow305 * fTemp8;
			float fTemp9 = fRec9[1] + fSlow304 * fTemp8;
			fRec10[0] = fRec10[1] + fSlow306 * fTemp9;
			float fTemp10 = fRec10[1] + fSlow302 * fTemp9;
			float fTemp11 = fTemp4 - (fRec10[1] + fSlow308 * (fSlow308 * (fSlow309 * fRec11[1] + fRec12[1]) + fSlow291 * fRec11[1])) + fSlow311 * fTemp10 + fSlow312 * fTemp9;
			float fTemp12 = fRec11[1] + fSlow310 * fTemp11;
			fRec11[0] = 2.0f * fTemp12 - fRec11[1];
			float fTemp13 = fRec12[1] + fSlow309 * fTemp12;
			fRec12[0] = 2.0f * fTemp13 - fRec12[1];
			float fTemp14 = fTemp10 + fSlow311 * (fTemp4 - (fTemp10 + 1.4142135f * fTemp9)) - fSlow308 * (fSlow308 * (fSlow309 * fRec13[1] + fRec14[1]) + fSlow291 * fRec13[1]);
			float fTemp15 = fRec13[1] + fSlow310 * fTemp14;
			fRec13[0] = 2.0f * fTemp15 - fRec13[1];
			float fTemp16 = fRec14[1] + fSlow309 * fTemp15;
			fRec14[0] = 2.0f * fTemp16 - fRec14[1];
			float fTemp17 = fTemp4 - fSlow321 * (fSlow315 * fRec15[1] + fSlow321 * (fSlow318 * fRec15[1] + fRec16[1]));
			float fTemp18 = fRec15[1] + fSlow320 * fTemp17;
			fRec15[0] = 2.0f * fTemp18 - fRec15[1];
			float fTemp19 = fRec16[1] + fSlow318 * fTemp18;
			fRec16[0] = 2.0f * fTemp19 - fRec16[1];
			float fTemp20 = fTemp4 - fSlow325 * (fSlow325 * (fSlow326 * fRec17[1] + fRec18[1]) + fSlow322 * fRec17[1]);
			float fTemp21 = fRec17[1] + fSlow327 * fTemp20;
			fRec17[0] = 2.0f * fTemp21 - fRec17[1];
			float fTemp22 = fRec18[1] + fSlow326 * fTemp21;
			fRec18[0] = 2.0f * fTemp22 - fRec18[1];
			float fTemp23 = ((iSlow278) ? ((iSlow313) ? fSlow323 * fTemp20 + fSlow325 * (fSlow325 * fTemp22 + fSlow291 * fTemp21) : ((iSlow314) ? fSlow319 * fTemp17 : fSlow317 * fTemp19)) : ((iSlow279) ? fSlow301 * fTemp14 + fSlow308 * (fSlow308 * fTemp16 + fSlow291 * fTemp15) : ((iSlow280) ? fSlow301 * fTemp11 + fSlow308 * (fSlow308 * fTemp13 + fSlow291 * fTemp12) : fSlow293 * fTemp5 + fSlow297 * (fSlow300 * fTemp6 + fSlow297 * fTemp7))));
			float fTemp24 = ((iSlow276) ? fTemp23 : ((iSlow276) ? 0.0f : fTemp23));
			float fTemp25 = fTemp24 - fSlow329 * (fSlow274 * fRec19[1] + fSlow329 * (fSlow330 * fRec19[1] + fRec20[1]));
			float fTemp26 = fRec19[1] + fSlow331 * fTemp25;
			fRec19[0] = 2.0f * fTemp26 - fRec19[1];
			float fTemp27 = fRec20[1] + fSlow330 * fTemp26;
			fRec20[0] = 2.0f * fTemp27 - fRec20[1];
			float fTemp28 = fTemp24 - (fSlow336 * fRec21[1] + fRec22[1]);
			fRec21[0] = fRec21[1] + fSlow338 * fTemp28;
			float fTemp29 = fRec21[1] + fSlow337 * fTemp28;
			fRec22[0] = fRec22[1] + fSlow339 * fTemp29;
			float fTemp30 = fRec22[1] + fSlow334 * fTemp29;
			float fTemp31 = fSlow335 * fTemp29 + fTemp24 + fSlow340 * fTemp30 - (fRec22[1] + fSlow342 * (fSlow342 * (fSlow343 * fRec23[1] + fRec24[1]) + fSlow273 * fRec23[1]));
			float fTemp32 = fRec23[1] + fSlow344 * fTemp31;
			fRec23[0] = 2.0f * fTemp32 - fRec23[1];
			float fTemp33 = fRec24[1] + fSlow343 * fTemp32;
			fRec24[0] = 2.0f * fTemp33 - fRec24[1];
			float fTemp34 = fTemp30 + fSlow340 * (fTemp24 - (fTemp30 + 1.4142135f * fTemp29)) - fSlow342 * (fSlow342 * (fSlow343 * fRec25[1] + fRec26[1]) + fSlow273 * fRec25[1]);
			float fTemp35 = fRec25[1] + fSlow344 * fTemp34;
			fRec25[0] = 2.0f * fTemp35 - fRec25[1];
			float fTemp36 = fRec26[1] + fSlow343 * fTemp35;
			fRec26[0] = 2.0f * fTemp36 - fRec26[1];
			float fTemp37 = fTemp24 - fSlow353 * (fSlow347 * fRec27[1] + fSlow353 * (fSlow350 * fRec27[1] + fRec28[1]));
			float fTemp38 = fRec27[1] + fSlow352 * fTemp37;
			fRec27[0] = 2.0f * fTemp38 - fRec27[1];
			float fTemp39 = fRec28[1] + fSlow350 * fTemp38;
			fRec28[0] = 2.0f * fTemp39 - fRec28[1];
			float fTemp40 = fTemp24 - fSlow357 * (fSlow357 * (fSlow358 * fRec29[1] + fRec30[1]) + fSlow354 * fRec29[1]);
			float fTemp41 = fRec29[1] + fSlow359 * fTemp40;
			fRec29[0] = 2.0f * fTemp41 - fRec29[1];
			float fTemp42 = fRec30[1] + fSlow358 * fTemp41;
			fRec30[0] = 2.0f * fTemp42 - fRec30[1];
			float fTemp43 = ((iSlow260) ? ((iSlow345) ? fSlow355 * fTemp40 + fSlow357 * (fSlow357 * fTemp42 + fSlow273 * fTemp41) : ((iSlow346) ? fSlow351 * fTemp37 : fSlow349 * fTemp39)) : ((iSlow261) ? fSlow333 * fTemp34 + fSlow342 * (fSlow342 * fTemp36 + fSlow273 * fTemp35) : ((iSlow262) ? fSlow333 * fTemp31 + fSlow342 * (fSlow342 * fTemp33 + fSlow273 * fTemp32) : fSlow275 * fTemp25 + fSlow329 * (fSlow332 * fTemp26 + fSlow329 * fTemp27))));
			float fTemp44 = ((iSlow258) ? fTemp43 : ((iSlow258) ? 0.0f : fTemp43));
			float fTemp45 = fTemp44 - fSlow361 * (fSlow256 * fRec31[1] + fSlow361 * (fSlow362 * fRec31[1] + fRec32[1]));
			float fTemp46 = fRec31[1] + fSlow363 * fTemp45;
			fRec31[0] = 2.0f * fTemp46 - fRec31[1];
			float fTemp47 = fRec32[1] + fSlow362 * fTemp46;
			fRec32[0] = 2.0f * fTemp47 - fRec32[1];
			float fTemp48 = fTemp44 - (fSlow368 * fRec33[1] + fRec34[1]);
			fRec33[0] = fRec33[1] + fSlow370 * fTemp48;
			float fTemp49 = fRec33[1] + fSlow369 * fTemp48;
			fRec34[0] = fRec34[1] + fSlow371 * fTemp49;
			float fTemp50 = fRec34[1] + fSlow366 * fTemp49;
			float fTemp51 = fSlow367 * fTemp49 + fTemp44 + fSlow372 * fTemp50 - (fRec34[1] + fSlow374 * (fSlow374 * (fSlow375 * fRec35[1] + fRec36[1]) + fSlow255 * fRec35[1]));
			float fTemp52 = fRec35[1] + fSlow376 * fTemp51;
			fRec35[0] = 2.0f * fTemp52 - fRec35[1];
			float fTemp53 = fRec36[1] + fSlow375 * fTemp52;
			fRec36[0] = 2.0f * fTemp53 - fRec36[1];
			float fTemp54 = fTemp50 + fSlow372 * (fTemp44 - (fTemp50 + 1.4142135f * fTemp49)) - fSlow374 * (fSlow374 * (fSlow375 * fRec37[1] + fRec38[1]) + fSlow255 * fRec37[1]);
			float fTemp55 = fRec37[1] + fSlow376 * fTemp54;
			fRec37[0] = 2.0f * fTemp55 - fRec37[1];
			float fTemp56 = fRec38[1] + fSlow375 * fTemp55;
			fRec38[0] = 2.0f * fTemp56 - fRec38[1];
			float fTemp57 = fTemp44 - fSlow385 * (fSlow379 * fRec39[1] + fSlow385 * (fSlow382 * fRec39[1] + fRec40[1]));
			float fTemp58 = fRec39[1] + fSlow384 * fTemp57;
			fRec39[0] = 2.0f * fTemp58 - fRec39[1];
			float fTemp59 = fRec40[1] + fSlow382 * fTemp58;
			fRec40[0] = 2.0f * fTemp59 - fRec40[1];
			float fTemp60 = fTemp44 - fSlow389 * (fSlow389 * (fSlow390 * fRec41[1] + fRec42[1]) + fSlow386 * fRec41[1]);
			float fTemp61 = fRec41[1] + fSlow391 * fTemp60;
			fRec41[0] = 2.0f * fTemp61 - fRec41[1];
			float fTemp62 = fRec42[1] + fSlow390 * fTemp61;
			fRec42[0] = 2.0f * fTemp62 - fRec42[1];
			float fTemp63 = ((iSlow242) ? ((iSlow377) ? fSlow387 * fTemp60 + fSlow389 * (fSlow389 * fTemp62 + fSlow255 * fTemp61) : ((iSlow378) ? fSlow383 * fTemp57 : fSlow381 * fTemp59)) : ((iSlow243) ? fSlow365 * fTemp54 + fSlow374 * (fSlow374 * fTemp56 + fSlow255 * fTemp55) : ((iSlow244) ? fSlow365 * fTemp51 + fSlow374 * (fSlow374 * fTemp53 + fSlow255 * fTemp52) : fSlow257 * fTemp45 + fSlow361 * (fSlow364 * fTemp46 + fSlow361 * fTemp47))));
			float fTemp64 = ((iSlow240) ? fTemp63 : ((iSlow240) ? 0.0f : fTemp63));
			float fTemp65 = fTemp64 - fSlow393 * (fSlow238 * fRec43[1] + fSlow393 * (fSlow394 * fRec43[1] + fRec44[1]));
			float fTemp66 = fRec43[1] + fSlow395 * fTemp65;
			fRec43[0] = 2.0f * fTemp66 - fRec43[1];
			float fTemp67 = fRec44[1] + fSlow394 * fTemp66;
			fRec44[0] = 2.0f * fTemp67 - fRec44[1];
			float fTemp68 = fTemp64 - (fSlow400 * fRec45[1] + fRec46[1]);
			fRec45[0] = fRec45[1] + fSlow402 * fTemp68;
			float fTemp69 = fRec45[1] + fSlow401 * fTemp68;
			fRec46[0] = fRec46[1] + fSlow403 * fTemp69;
			float fTemp70 = fRec46[1] + fSlow398 * fTemp69;
			float fTemp71 = fSlow399 * fTemp69 + fTemp64 + fSlow404 * fTemp70 - (fRec46[1] + fSlow406 * (fSlow406 * (fSlow407 * fRec47[1] + fRec48[1]) + fSlow237 * fRec47[1]));
			float fTemp72 = fRec47[1] + fSlow408 * fTemp71;
			fRec47[0] = 2.0f * fTemp72 - fRec47[1];
			float fTemp73 = fRec48[1] + fSlow407 * fTemp72;
			fRec48[0] = 2.0f * fTemp73 - fRec48[1];
			float fTemp74 = fTemp70 + fSlow404 * (fTemp64 - (fTemp70 + 1.4142135f * fTemp69)) - fSlow406 * (fSlow406 * (fSlow407 * fRec49[1] + fRec50[1]) + fSlow237 * fRec49[1]);
			float fTemp75 = fRec49[1] + fSlow408 * fTemp74;
			fRec49[0] = 2.0f * fTemp75 - fRec49[1];
			float fTemp76 = fRec50[1] + fSlow407 * fTemp75;
			fRec50[0] = 2.0f * fTemp76 - fRec50[1];
			float fTemp77 = fTemp64 - fSlow417 * (fSlow411 * fRec51[1] + fSlow417 * (fSlow414 * fRec51[1] + fRec52[1]));
			float fTemp78 = fRec51[1] + fSlow416 * fTemp77;
			fRec51[0] = 2.0f * fTemp78 - fRec51[1];
			float fTemp79 = fRec52[1] + fSlow414 * fTemp78;
			fRec52[0] = 2.0f * fTemp79 - fRec52[1];
			float fTemp80 = fTemp64 - fSlow421 * (fSlow421 * (fSlow422 * fRec53[1] + fRec54[1]) + fSlow418 * fRec53[1]);
			float fTemp81 = fRec53[1] + fSlow423 * fTemp80;
			fRec53[0] = 2.0f * fTemp81 - fRec53[1];
			float fTemp82 = fRec54[1] + fSlow422 * fTemp81;
			fRec54[0] = 2.0f * fTemp82 - fRec54[1];
			float fTemp83 = ((iSlow224) ? ((iSlow409) ? fSlow419 * fTemp80 + fSlow421 * (fSlow421 * fTemp82 + fSlow237 * fTemp81) : ((iSlow410) ? fSlow415 * fTemp77 : fSlow413 * fTemp79)) : ((iSlow225) ? fSlow397 * fTemp74 + fSlow406 * (fSlow406 * fTemp76 + fSlow237 * fTemp75) : ((iSlow226) ? fSlow397 * fTemp71 + fSlow406 * (fSlow406 * fTemp73 + fSlow237 * fTemp72) : fSlow239 * fTemp65 + fSlow393 * (fSlow396 * fTemp66 + fSlow393 * fTemp67))));
			float fTemp84 = ((iSlow222) ? fTemp83 : ((iSlow222) ? 0.0f : fTemp83));
			float fTemp85 = fTemp84 - fSlow425 * (fSlow220 * fRec55[1] + fSlow425 * (fSlow426 * fRec55[1] + fRec56[1]));
			float fTemp86 = fRec55[1] + fSlow427 * fTemp85;
			fRec55[0] = 2.0f * fTemp86 - fRec55[1];
			float fTemp87 = fRec56[1] + fSlow426 * fTemp86;
			fRec56[0] = 2.0f * fTemp87 - fRec56[1];
			float fTemp88 = fTemp84 - (fSlow432 * fRec57[1] + fRec58[1]);
			fRec57[0] = fRec57[1] + fSlow434 * fTemp88;
			float fTemp89 = fRec57[1] + fSlow433 * fTemp88;
			fRec58[0] = fRec58[1] + fSlow435 * fTemp89;
			float fTemp90 = fRec58[1] + fSlow430 * fTemp89;
			float fTemp91 = fSlow431 * fTemp89 + fTemp84 + fSlow436 * fTemp90 - (fRec58[1] + fSlow438 * (fSlow438 * (fSlow439 * fRec59[1] + fRec60[1]) + fSlow219 * fRec59[1]));
			float fTemp92 = fRec59[1] + fSlow440 * fTemp91;
			fRec59[0] = 2.0f * fTemp92 - fRec59[1];
			float fTemp93 = fRec60[1] + fSlow439 * fTemp92;
			fRec60[0] = 2.0f * fTemp93 - fRec60[1];
			float fTemp94 = fTemp90 + fSlow436 * (fTemp84 - (fTemp90 + 1.4142135f * fTemp89)) - fSlow438 * (fSlow438 * (fSlow439 * fRec61[1] + fRec62[1]) + fSlow219 * fRec61[1]);
			float fTemp95 = fRec61[1] + fSlow440 * fTemp94;
			fRec61[0] = 2.0f * fTemp95 - fRec61[1];
			float fTemp96 = fRec62[1] + fSlow439 * fTemp95;
			fRec62[0] = 2.0f * fTemp96 - fRec62[1];
			float fTemp97 = fTemp84 - fSlow449 * (fSlow443 * fRec63[1] + fSlow449 * (fSlow446 * fRec63[1] + fRec64[1]));
			float fTemp98 = fRec63[1] + fSlow448 * fTemp97;
			fRec63[0] = 2.0f * fTemp98 - fRec63[1];
			float fTemp99 = fRec64[1] + fSlow446 * fTemp98;
			fRec64[0] = 2.0f * fTemp99 - fRec64[1];
			float fTemp100 = fTemp84 - fSlow453 * (fSlow453 * (fSlow454 * fRec65[1] + fRec66[1]) + fSlow450 * fRec65[1]);
			float fTemp101 = fRec65[1] + fSlow455 * fTemp100;
			fRec65[0] = 2.0f * fTemp101 - fRec65[1];
			float fTemp102 = fRec66[1] + fSlow454 * fTemp101;
			fRec66[0] = 2.0f * fTemp102 - fRec66[1];
			float fTemp103 = ((iSlow206) ? ((iSlow441) ? fSlow451 * fTemp100 + fSlow453 * (fSlow453 * fTemp102 + fSlow219 * fTemp101) : ((iSlow442) ? fSlow447 * fTemp97 : fSlow445 * fTemp99)) : ((iSlow207) ? fSlow429 * fTemp94 + fSlow438 * (fSlow438 * fTemp96 + fSlow219 * fTemp95) : ((iSlow208) ? fSlow429 * fTemp91 + fSlow438 * (fSlow438 * fTemp93 + fSlow219 * fTemp92) : fSlow221 * fTemp85 + fSlow425 * (fSlow428 * fTemp86 + fSlow425 * fTemp87))));
			float fTemp104 = ((iSlow204) ? fTemp103 : ((iSlow204) ? 0.0f : fTemp103));
			float fTemp105 = fTemp104 - fSlow457 * (fSlow202 * fRec67[1] + fSlow457 * (fSlow458 * fRec67[1] + fRec68[1]));
			float fTemp106 = fRec67[1] + fSlow459 * fTemp105;
			fRec67[0] = 2.0f * fTemp106 - fRec67[1];
			float fTemp107 = fRec68[1] + fSlow458 * fTemp106;
			fRec68[0] = 2.0f * fTemp107 - fRec68[1];
			float fTemp108 = fTemp104 - (fSlow464 * fRec69[1] + fRec70[1]);
			fRec69[0] = fRec69[1] + fSlow466 * fTemp108;
			float fTemp109 = fRec69[1] + fSlow465 * fTemp108;
			fRec70[0] = fRec70[1] + fSlow467 * fTemp109;
			float fTemp110 = fRec70[1] + fSlow462 * fTemp109;
			float fTemp111 = fSlow463 * fTemp109 + fTemp104 + fSlow468 * fTemp110 - (fRec70[1] + fSlow470 * (fSlow470 * (fSlow471 * fRec71[1] + fRec72[1]) + fSlow201 * fRec71[1]));
			float fTemp112 = fRec71[1] + fSlow472 * fTemp111;
			fRec71[0] = 2.0f * fTemp112 - fRec71[1];
			float fTemp113 = fRec72[1] + fSlow471 * fTemp112;
			fRec72[0] = 2.0f * fTemp113 - fRec72[1];
			float fTemp114 = fTemp110 + fSlow468 * (fTemp104 - (fTemp110 + 1.4142135f * fTemp109)) - fSlow470 * (fSlow470 * (fSlow471 * fRec73[1] + fRec74[1]) + fSlow201 * fRec73[1]);
			float fTemp115 = fRec73[1] + fSlow472 * fTemp114;
			fRec73[0] = 2.0f * fTemp115 - fRec73[1];
			float fTemp116 = fRec74[1] + fSlow471 * fTemp115;
			fRec74[0] = 2.0f * fTemp116 - fRec74[1];
			float fTemp117 = fTemp104 - fSlow481 * (fSlow475 * fRec75[1] + fSlow481 * (fSlow478 * fRec75[1] + fRec76[1]));
			float fTemp118 = fRec75[1] + fSlow480 * fTemp117;
			fRec75[0] = 2.0f * fTemp118 - fRec75[1];
			float fTemp119 = fRec76[1] + fSlow478 * fTemp118;
			fRec76[0] = 2.0f * fTemp119 - fRec76[1];
			float fTemp120 = fTemp104 - fSlow485 * (fSlow485 * (fSlow486 * fRec77[1] + fRec78[1]) + fSlow482 * fRec77[1]);
			float fTemp121 = fRec77[1] + fSlow487 * fTemp120;
			fRec77[0] = 2.0f * fTemp121 - fRec77[1];
			float fTemp122 = fRec78[1] + fSlow486 * fTemp121;
			fRec78[0] = 2.0f * fTemp122 - fRec78[1];
			float fTemp123 = ((iSlow188) ? ((iSlow473) ? fSlow483 * fTemp120 + fSlow485 * (fSlow485 * fTemp122 + fSlow201 * fTemp121) : ((iSlow474) ? fSlow479 * fTemp117 : fSlow477 * fTemp119)) : ((iSlow189) ? fSlow461 * fTemp114 + fSlow470 * (fSlow470 * fTemp116 + fSlow201 * fTemp115) : ((iSlow190) ? fSlow461 * fTemp111 + fSlow470 * (fSlow470 * fTemp113 + fSlow201 * fTemp112) : fSlow203 * fTemp105 + fSlow457 * (fSlow460 * fTemp106 + fSlow457 * fTemp107))));
			float fTemp124 = ((iSlow186) ? fTemp123 : ((iSlow186) ? 0.0f : fTemp123));
			float fTemp125 = fTemp124 - fSlow489 * (fSlow184 * fRec79[1] + fSlow489 * (fSlow490 * fRec79[1] + fRec80[1]));
			float fTemp126 = fRec79[1] + fSlow491 * fTemp125;
			fRec79[0] = 2.0f * fTemp126 - fRec79[1];
			float fTemp127 = fRec80[1] + fSlow490 * fTemp126;
			fRec80[0] = 2.0f * fTemp127 - fRec80[1];
			float fTemp128 = fTemp124 - (fSlow496 * fRec81[1] + fRec82[1]);
			fRec81[0] = fRec81[1] + fSlow498 * fTemp128;
			float fTemp129 = fRec81[1] + fSlow497 * fTemp128;
			fRec82[0] = fRec82[1] + fSlow499 * fTemp129;
			float fTemp130 = fRec82[1] + fSlow494 * fTemp129;
			float fTemp131 = fSlow495 * fTemp129 + fTemp124 + fSlow500 * fTemp130 - (fRec82[1] + fSlow502 * (fSlow502 * (fSlow503 * fRec83[1] + fRec84[1]) + fSlow183 * fRec83[1]));
			float fTemp132 = fRec83[1] + fSlow504 * fTemp131;
			fRec83[0] = 2.0f * fTemp132 - fRec83[1];
			float fTemp133 = fRec84[1] + fSlow503 * fTemp132;
			fRec84[0] = 2.0f * fTemp133 - fRec84[1];
			float fTemp134 = fTemp130 + fSlow500 * (fTemp124 - (fTemp130 + 1.4142135f * fTemp129)) - fSlow502 * (fSlow502 * (fSlow503 * fRec85[1] + fRec86[1]) + fSlow183 * fRec85[1]);
			float fTemp135 = fRec85[1] + fSlow504 * fTemp134;
			fRec85[0] = 2.0f * fTemp135 - fRec85[1];
			float fTemp136 = fRec86[1] + fSlow503 * fTemp135;
			fRec86[0] = 2.0f * fTemp136 - fRec86[1];
			float fTemp137 = fTemp124 - fSlow513 * (fSlow507 * fRec87[1] + fSlow513 * (fSlow510 * fRec87[1] + fRec88[1]));
			float fTemp138 = fRec87[1] + fSlow512 * fTemp137;
			fRec87[0] = 2.0f * fTemp138 - fRec87[1];
			float fTemp139 = fRec88[1] + fSlow510 * fTemp138;
			fRec88[0] = 2.0f * fTemp139 - fRec88[1];
			float fTemp140 = fTemp124 - fSlow517 * (fSlow517 * (fSlow518 * fRec89[1] + fRec90[1]) + fSlow514 * fRec89[1]);
			float fTemp141 = fRec89[1] + fSlow519 * fTemp140;
			fRec89[0] = 2.0f * fTemp141 - fRec89[1];
			float fTemp142 = fRec90[1] + fSlow518 * fTemp141;
			fRec90[0] = 2.0f * fTemp142 - fRec90[1];
			float fTemp143 = ((iSlow170) ? ((iSlow505) ? fSlow515 * fTemp140 + fSlow517 * (fSlow517 * fTemp142 + fSlow183 * fTemp141) : ((iSlow506) ? fSlow511 * fTemp137 : fSlow509 * fTemp139)) : ((iSlow171) ? fSlow493 * fTemp134 + fSlow502 * (fSlow502 * fTemp136 + fSlow183 * fTemp135) : ((iSlow172) ? fSlow493 * fTemp131 + fSlow502 * (fSlow502 * fTemp133 + fSlow183 * fTemp132) : fSlow185 * fTemp125 + fSlow489 * (fSlow492 * fTemp126 + fSlow489 * fTemp127))));
			float fTemp144 = ((iSlow168) ? fTemp143 : ((iSlow168) ? 0.0f : fTemp143));
			float fTemp145 = fTemp144 - fSlow521 * (fSlow166 * fRec91[1] + fSlow521 * (fSlow522 * fRec91[1] + fRec92[1]));
			float fTemp146 = fRec91[1] + fSlow523 * fTemp145;
			fRec91[0] = 2.0f * fTemp146 - fRec91[1];
			float fTemp147 = fRec92[1] + fSlow522 * fTemp146;
			fRec92[0] = 2.0f * fTemp147 - fRec92[1];
			float fTemp148 = fTemp144 - (fSlow528 * fRec93[1] + fRec94[1]);
			fRec93[0] = fRec93[1] + fSlow530 * fTemp148;
			float fTemp149 = fRec93[1] + fSlow529 * fTemp148;
			fRec94[0] = fRec94[1] + fSlow531 * fTemp149;
			float fTemp150 = fRec94[1] + fSlow526 * fTemp149;
			float fTemp151 = fSlow527 * fTemp149 + fTemp144 + fSlow532 * fTemp150 - (fRec94[1] + fSlow534 * (fSlow534 * (fSlow535 * fRec95[1] + fRec96[1]) + fSlow165 * fRec95[1]));
			float fTemp152 = fRec95[1] + fSlow536 * fTemp151;
			fRec95[0] = 2.0f * fTemp152 - fRec95[1];
			float fTemp153 = fRec96[1] + fSlow535 * fTemp152;
			fRec96[0] = 2.0f * fTemp153 - fRec96[1];
			float fTemp154 = fTemp150 + fSlow532 * (fTemp144 - (fTemp150 + 1.4142135f * fTemp149)) - fSlow534 * (fSlow534 * (fSlow535 * fRec97[1] + fRec98[1]) + fSlow165 * fRec97[1]);
			float fTemp155 = fRec97[1] + fSlow536 * fTemp154;
			fRec97[0] = 2.0f * fTemp155 - fRec97[1];
			float fTemp156 = fRec98[1] + fSlow535 * fTemp155;
			fRec98[0] = 2.0f * fTemp156 - fRec98[1];
			float fTemp157 = fTemp144 - fSlow545 * (fSlow539 * fRec99[1] + fSlow545 * (fSlow542 * fRec99[1] + fRec100[1]));
			float fTemp158 = fRec99[1] + fSlow544 * fTemp157;
			fRec99[0] = 2.0f * fTemp158 - fRec99[1];
			float fTemp159 = fRec100[1] + fSlow542 * fTemp158;
			fRec100[0] = 2.0f * fTemp159 - fRec100[1];
			float fTemp160 = fTemp144 - fSlow549 * (fSlow549 * (fSlow550 * fRec101[1] + fRec102[1]) + fSlow546 * fRec101[1]);
			float fTemp161 = fRec101[1] + fSlow551 * fTemp160;
			fRec101[0] = 2.0f * fTemp161 - fRec101[1];
			float fTemp162 = fRec102[1] + fSlow550 * fTemp161;
			fRec102[0] = 2.0f * fTemp162 - fRec102[1];
			float fTemp163 = ((iSlow152) ? ((iSlow537) ? fSlow547 * fTemp160 + fSlow549 * (fSlow549 * fTemp162 + fSlow165 * fTemp161) : ((iSlow538) ? fSlow543 * fTemp157 : fSlow541 * fTemp159)) : ((iSlow153) ? fSlow525 * fTemp154 + fSlow534 * (fSlow534 * fTemp156 + fSlow165 * fTemp155) : ((iSlow154) ? fSlow525 * fTemp151 + fSlow534 * (fSlow534 * fTemp153 + fSlow165 * fTemp152) : fSlow167 * fTemp145 + fSlow521 * (fSlow524 * fTemp146 + fSlow521 * fTemp147))));
			float fTemp164 = ((iSlow150) ? fTemp163 : ((iSlow150) ? 0.0f : fTemp163));
			float fTemp165 = fTemp164 - fSlow553 * (fSlow148 * fRec103[1] + fSlow553 * (fSlow554 * fRec103[1] + fRec104[1]));
			float fTemp166 = fRec103[1] + fSlow555 * fTemp165;
			fRec103[0] = 2.0f * fTemp166 - fRec103[1];
			float fTemp167 = fRec104[1] + fSlow554 * fTemp166;
			fRec104[0] = 2.0f * fTemp167 - fRec104[1];
			float fTemp168 = fTemp164 - (fSlow560 * fRec105[1] + fRec106[1]);
			fRec105[0] = fRec105[1] + fSlow562 * fTemp168;
			float fTemp169 = fRec105[1] + fSlow561 * fTemp168;
			fRec106[0] = fRec106[1] + fSlow563 * fTemp169;
			float fTemp170 = fRec106[1] + fSlow558 * fTemp169;
			float fTemp171 = fSlow559 * fTemp169 + fTemp164 + fSlow564 * fTemp170 - (fRec106[1] + fSlow566 * (fSlow566 * (fSlow567 * fRec107[1] + fRec108[1]) + fSlow147 * fRec107[1]));
			float fTemp172 = fRec107[1] + fSlow568 * fTemp171;
			fRec107[0] = 2.0f * fTemp172 - fRec107[1];
			float fTemp173 = fRec108[1] + fSlow567 * fTemp172;
			fRec108[0] = 2.0f * fTemp173 - fRec108[1];
			float fTemp174 = fTemp170 + fSlow564 * (fTemp164 - (fTemp170 + 1.4142135f * fTemp169)) - fSlow566 * (fSlow566 * (fSlow567 * fRec109[1] + fRec110[1]) + fSlow147 * fRec109[1]);
			float fTemp175 = fRec109[1] + fSlow568 * fTemp174;
			fRec109[0] = 2.0f * fTemp175 - fRec109[1];
			float fTemp176 = fRec110[1] + fSlow567 * fTemp175;
			fRec110[0] = 2.0f * fTemp176 - fRec110[1];
			float fTemp177 = fTemp164 - fSlow577 * (fSlow571 * fRec111[1] + fSlow577 * (fSlow574 * fRec111[1] + fRec112[1]));
			float fTemp178 = fRec111[1] + fSlow576 * fTemp177;
			fRec111[0] = 2.0f * fTemp178 - fRec111[1];
			float fTemp179 = fRec112[1] + fSlow574 * fTemp178;
			fRec112[0] = 2.0f * fTemp179 - fRec112[1];
			float fTemp180 = fTemp164 - fSlow581 * (fSlow581 * (fSlow582 * fRec113[1] + fRec114[1]) + fSlow578 * fRec113[1]);
			float fTemp181 = fRec113[1] + fSlow583 * fTemp180;
			fRec113[0] = 2.0f * fTemp181 - fRec113[1];
			float fTemp182 = fRec114[1] + fSlow582 * fTemp181;
			fRec114[0] = 2.0f * fTemp182 - fRec114[1];
			float fTemp183 = ((iSlow134) ? ((iSlow569) ? fSlow579 * fTemp180 + fSlow581 * (fSlow581 * fTemp182 + fSlow147 * fTemp181) : ((iSlow570) ? fSlow575 * fTemp177 : fSlow573 * fTemp179)) : ((iSlow135) ? fSlow557 * fTemp174 + fSlow566 * (fSlow566 * fTemp176 + fSlow147 * fTemp175) : ((iSlow136) ? fSlow557 * fTemp171 + fSlow566 * (fSlow566 * fTemp173 + fSlow147 * fTemp172) : fSlow149 * fTemp165 + fSlow553 * (fSlow556 * fTemp166 + fSlow553 * fTemp167))));
			float fTemp184 = ((iSlow132) ? fTemp183 : ((iSlow132) ? 0.0f : fTemp183));
			float fTemp185 = fTemp184 - fSlow585 * (fSlow130 * fRec115[1] + fSlow585 * (fSlow586 * fRec115[1] + fRec116[1]));
			float fTemp186 = fRec115[1] + fSlow587 * fTemp185;
			fRec115[0] = 2.0f * fTemp186 - fRec115[1];
			float fTemp187 = fRec116[1] + fSlow586 * fTemp186;
			fRec116[0] = 2.0f * fTemp187 - fRec116[1];
			float fTemp188 = fTemp184 - (fSlow592 * fRec117[1] + fRec118[1]);
			fRec117[0] = fRec117[1] + fSlow594 * fTemp188;
			float fTemp189 = fRec117[1] + fSlow593 * fTemp188;
			fRec118[0] = fRec118[1] + fSlow595 * fTemp189;
			float fTemp190 = fRec118[1] + fSlow590 * fTemp189;
			float fTemp191 = fSlow591 * fTemp189 + fTemp184 + fSlow596 * fTemp190 - (fRec118[1] + fSlow598 * (fSlow598 * (fSlow599 * fRec119[1] + fRec120[1]) + fSlow129 * fRec119[1]));
			float fTemp192 = fRec119[1] + fSlow600 * fTemp191;
			fRec119[0] = 2.0f * fTemp192 - fRec119[1];
			float fTemp193 = fRec120[1] + fSlow599 * fTemp192;
			fRec120[0] = 2.0f * fTemp193 - fRec120[1];
			float fTemp194 = fTemp190 + fSlow596 * (fTemp184 - (fTemp190 + 1.4142135f * fTemp189)) - fSlow598 * (fSlow598 * (fSlow599 * fRec121[1] + fRec122[1]) + fSlow129 * fRec121[1]);
			float fTemp195 = fRec121[1] + fSlow600 * fTemp194;
			fRec121[0] = 2.0f * fTemp195 - fRec121[1];
			float fTemp196 = fRec122[1] + fSlow599 * fTemp195;
			fRec122[0] = 2.0f * fTemp196 - fRec122[1];
			float fTemp197 = fTemp184 - fSlow609 * (fSlow603 * fRec123[1] + fSlow609 * (fSlow606 * fRec123[1] + fRec124[1]));
			float fTemp198 = fRec123[1] + fSlow608 * fTemp197;
			fRec123[0] = 2.0f * fTemp198 - fRec123[1];
			float fTemp199 = fRec124[1] + fSlow606 * fTemp198;
			fRec124[0] = 2.0f * fTemp199 - fRec124[1];
			float fTemp200 = fTemp184 - fSlow613 * (fSlow613 * (fSlow614 * fRec125[1] + fRec126[1]) + fSlow610 * fRec125[1]);
			float fTemp201 = fRec125[1] + fSlow615 * fTemp200;
			fRec125[0] = 2.0f * fTemp201 - fRec125[1];
			float fTemp202 = fRec126[1] + fSlow614 * fTemp201;
			fRec126[0] = 2.0f * fTemp202 - fRec126[1];
			float fTemp203 = ((iSlow116) ? ((iSlow601) ? fSlow611 * fTemp200 + fSlow613 * (fSlow613 * fTemp202 + fSlow129 * fTemp201) : ((iSlow602) ? fSlow607 * fTemp197 : fSlow605 * fTemp199)) : ((iSlow117) ? fSlow589 * fTemp194 + fSlow598 * (fSlow598 * fTemp196 + fSlow129 * fTemp195) : ((iSlow118) ? fSlow589 * fTemp191 + fSlow598 * (fSlow598 * fTemp193 + fSlow129 * fTemp192) : fSlow131 * fTemp185 + fSlow585 * (fSlow588 * fTemp186 + fSlow585 * fTemp187))));
			float fTemp204 = ((iSlow114) ? fTemp203 : ((iSlow114) ? 0.0f : fTemp203));
			float fTemp205 = fTemp204 - fSlow617 * (fSlow112 * fRec127[1] + fSlow617 * (fSlow618 * fRec127[1] + fRec128[1]));
			float fTemp206 = fRec127[1] + fSlow619 * fTemp205;
			fRec127[0] = 2.0f * fTemp206 - fRec127[1];
			float fTemp207 = fRec128[1] + fSlow618 * fTemp206;
			fRec128[0] = 2.0f * fTemp207 - fRec128[1];
			float fTemp208 = fTemp204 - (fSlow624 * fRec129[1] + fRec130[1]);
			fRec129[0] = fRec129[1] + fSlow626 * fTemp208;
			float fTemp209 = fRec129[1] + fSlow625 * fTemp208;
			fRec130[0] = fRec130[1] + fSlow627 * fTemp209;
			float fTemp210 = fRec130[1] + fSlow622 * fTemp209;
			float fTemp211 = fSlow623 * fTemp209 + fTemp204 + fSlow628 * fTemp210 - (fRec130[1] + fSlow630 * (fSlow630 * (fSlow631 * fRec131[1] + fRec132[1]) + fSlow111 * fRec131[1]));
			float fTemp212 = fRec131[1] + fSlow632 * fTemp211;
			fRec131[0] = 2.0f * fTemp212 - fRec131[1];
			float fTemp213 = fRec132[1] + fSlow631 * fTemp212;
			fRec132[0] = 2.0f * fTemp213 - fRec132[1];
			float fTemp214 = fTemp210 + fSlow628 * (fTemp204 - (fTemp210 + 1.4142135f * fTemp209)) - fSlow630 * (fSlow630 * (fSlow631 * fRec133[1] + fRec134[1]) + fSlow111 * fRec133[1]);
			float fTemp215 = fRec133[1] + fSlow632 * fTemp214;
			fRec133[0] = 2.0f * fTemp215 - fRec133[1];
			float fTemp216 = fRec134[1] + fSlow631 * fTemp215;
			fRec134[0] = 2.0f * fTemp216 - fRec134[1];
			float fTemp217 = fTemp204 - fSlow641 * (fSlow635 * fRec135[1] + fSlow641 * (fSlow638 * fRec135[1] + fRec136[1]));
			float fTemp218 = fRec135[1] + fSlow640 * fTemp217;
			fRec135[0] = 2.0f * fTemp218 - fRec135[1];
			float fTemp219 = fRec136[1] + fSlow638 * fTemp218;
			fRec136[0] = 2.0f * fTemp219 - fRec136[1];
			float fTemp220 = fTemp204 - fSlow645 * (fSlow645 * (fSlow646 * fRec137[1] + fRec138[1]) + fSlow642 * fRec137[1]);
			float fTemp221 = fRec137[1] + fSlow647 * fTemp220;
			fRec137[0] = 2.0f * fTemp221 - fRec137[1];
			float fTemp222 = fRec138[1] + fSlow646 * fTemp221;
			fRec138[0] = 2.0f * fTemp222 - fRec138[1];
			float fTemp223 = ((iSlow98) ? ((iSlow633) ? fSlow643 * fTemp220 + fSlow645 * (fSlow645 * fTemp222 + fSlow111 * fTemp221) : ((iSlow634) ? fSlow639 * fTemp217 : fSlow637 * fTemp219)) : ((iSlow99) ? fSlow621 * fTemp214 + fSlow630 * (fSlow630 * fTemp216 + fSlow111 * fTemp215) : ((iSlow100) ? fSlow621 * fTemp211 + fSlow630 * (fSlow630 * fTemp213 + fSlow111 * fTemp212) : fSlow113 * fTemp205 + fSlow617 * (fSlow620 * fTemp206 + fSlow617 * fTemp207))));
			float fTemp224 = ((iSlow96) ? fTemp223 : ((iSlow96) ? 0.0f : fTemp223));
			float fTemp225 = fTemp224 - fSlow649 * (fSlow94 * fRec139[1] + fSlow649 * (fSlow650 * fRec139[1] + fRec140[1]));
			float fTemp226 = fRec139[1] + fSlow651 * fTemp225;
			fRec139[0] = 2.0f * fTemp226 - fRec139[1];
			float fTemp227 = fRec140[1] + fSlow650 * fTemp226;
			fRec140[0] = 2.0f * fTemp227 - fRec140[1];
			float fTemp228 = fTemp224 - (fSlow656 * fRec141[1] + fRec142[1]);
			fRec141[0] = fRec141[1] + fSlow658 * fTemp228;
			float fTemp229 = fRec141[1] + fSlow657 * fTemp228;
			fRec142[0] = fRec142[1] + fSlow659 * fTemp229;
			float fTemp230 = fRec142[1] + fSlow654 * fTemp229;
			float fTemp231 = fSlow655 * fTemp229 + fTemp224 + fSlow660 * fTemp230 - (fRec142[1] + fSlow662 * (fSlow662 * (fSlow663 * fRec143[1] + fRec144[1]) + fSlow93 * fRec143[1]));
			float fTemp232 = fRec143[1] + fSlow664 * fTemp231;
			fRec143[0] = 2.0f * fTemp232 - fRec143[1];
			float fTemp233 = fRec144[1] + fSlow663 * fTemp232;
			fRec144[0] = 2.0f * fTemp233 - fRec144[1];
			float fTemp234 = fTemp230 + fSlow660 * (fTemp224 - (fTemp230 + 1.4142135f * fTemp229)) - fSlow662 * (fSlow662 * (fSlow663 * fRec145[1] + fRec146[1]) + fSlow93 * fRec145[1]);
			float fTemp235 = fRec145[1] + fSlow664 * fTemp234;
			fRec145[0] = 2.0f * fTemp235 - fRec145[1];
			float fTemp236 = fRec146[1] + fSlow663 * fTemp235;
			fRec146[0] = 2.0f * fTemp236 - fRec146[1];
			float fTemp237 = fTemp224 - fSlow673 * (fSlow667 * fRec147[1] + fSlow673 * (fSlow670 * fRec147[1] + fRec148[1]));
			float fTemp238 = fRec147[1] + fSlow672 * fTemp237;
			fRec147[0] = 2.0f * fTemp238 - fRec147[1];
			float fTemp239 = fRec148[1] + fSlow670 * fTemp238;
			fRec148[0] = 2.0f * fTemp239 - fRec148[1];
			float fTemp240 = fTemp224 - fSlow677 * (fSlow677 * (fSlow678 * fRec149[1] + fRec150[1]) + fSlow674 * fRec149[1]);
			float fTemp241 = fRec149[1] + fSlow679 * fTemp240;
			fRec149[0] = 2.0f * fTemp241 - fRec149[1];
			float fTemp242 = fRec150[1] + fSlow678 * fTemp241;
			fRec150[0] = 2.0f * fTemp242 - fRec150[1];
			float fTemp243 = ((iSlow80) ? ((iSlow665) ? fSlow675 * fTemp240 + fSlow677 * (fSlow677 * fTemp242 + fSlow93 * fTemp241) : ((iSlow666) ? fSlow671 * fTemp237 : fSlow669 * fTemp239)) : ((iSlow81) ? fSlow653 * fTemp234 + fSlow662 * (fSlow662 * fTemp236 + fSlow93 * fTemp235) : ((iSlow82) ? fSlow653 * fTemp231 + fSlow662 * (fSlow662 * fTemp233 + fSlow93 * fTemp232) : fSlow95 * fTemp225 + fSlow649 * (fSlow652 * fTemp226 + fSlow649 * fTemp227))));
			float fTemp244 = ((iSlow78) ? fTemp243 : ((iSlow78) ? 0.0f : fTemp243));
			float fTemp245 = fTemp244 - fSlow681 * (fSlow76 * fRec151[1] + fSlow681 * (fSlow682 * fRec151[1] + fRec152[1]));
			float fTemp246 = fRec151[1] + fSlow683 * fTemp245;
			fRec151[0] = 2.0f * fTemp246 - fRec151[1];
			float fTemp247 = fRec152[1] + fSlow682 * fTemp246;
			fRec152[0] = 2.0f * fTemp247 - fRec152[1];
			float fTemp248 = fTemp244 - (fSlow688 * fRec153[1] + fRec154[1]);
			fRec153[0] = fRec153[1] + fSlow690 * fTemp248;
			float fTemp249 = fRec153[1] + fSlow689 * fTemp248;
			fRec154[0] = fRec154[1] + fSlow691 * fTemp249;
			float fTemp250 = fRec154[1] + fSlow686 * fTemp249;
			float fTemp251 = fSlow687 * fTemp249 + fTemp244 + fSlow692 * fTemp250 - (fRec154[1] + fSlow694 * (fSlow694 * (fSlow695 * fRec155[1] + fRec156[1]) + fSlow75 * fRec155[1]));
			float fTemp252 = fRec155[1] + fSlow696 * fTemp251;
			fRec155[0] = 2.0f * fTemp252 - fRec155[1];
			float fTemp253 = fRec156[1] + fSlow695 * fTemp252;
			fRec156[0] = 2.0f * fTemp253 - fRec156[1];
			float fTemp254 = fTemp250 + fSlow692 * (fTemp244 - (fTemp250 + 1.4142135f * fTemp249)) - fSlow694 * (fSlow694 * (fSlow695 * fRec157[1] + fRec158[1]) + fSlow75 * fRec157[1]);
			float fTemp255 = fRec157[1] + fSlow696 * fTemp254;
			fRec157[0] = 2.0f * fTemp255 - fRec157[1];
			float fTemp256 = fRec158[1] + fSlow695 * fTemp255;
			fRec158[0] = 2.0f * fTemp256 - fRec158[1];
			float fTemp257 = fTemp244 - fSlow705 * (fSlow699 * fRec159[1] + fSlow705 * (fSlow702 * fRec159[1] + fRec160[1]));
			float fTemp258 = fRec159[1] + fSlow704 * fTemp257;
			fRec159[0] = 2.0f * fTemp258 - fRec159[1];
			float fTemp259 = fRec160[1] + fSlow702 * fTemp258;
			fRec160[0] = 2.0f * fTemp259 - fRec160[1];
			float fTemp260 = fTemp244 - fSlow709 * (fSlow709 * (fSlow710 * fRec161[1] + fRec162[1]) + fSlow706 * fRec161[1]);
			float fTemp261 = fRec161[1] + fSlow711 * fTemp260;
			fRec161[0] = 2.0f * fTemp261 - fRec161[1];
			float fTemp262 = fRec162[1] + fSlow710 * fTemp261;
			fRec162[0] = 2.0f * fTemp262 - fRec162[1];
			float fTemp263 = ((iSlow62) ? ((iSlow697) ? fSlow707 * fTemp260 + fSlow709 * (fSlow709 * fTemp262 + fSlow75 * fTemp261) : ((iSlow698) ? fSlow703 * fTemp257 : fSlow701 * fTemp259)) : ((iSlow63) ? fSlow685 * fTemp254 + fSlow694 * (fSlow694 * fTemp256 + fSlow75 * fTemp255) : ((iSlow64) ? fSlow685 * fTemp251 + fSlow694 * (fSlow694 * fTemp253 + fSlow75 * fTemp252) : fSlow77 * fTemp245 + fSlow681 * (fSlow684 * fTemp246 + fSlow681 * fTemp247))));
			float fTemp264 = ((iSlow60) ? fTemp263 : ((iSlow60) ? 0.0f : fTemp263));
			float fTemp265 = fTemp264 - fSlow713 * (fSlow58 * fRec163[1] + fSlow713 * (fSlow714 * fRec163[1] + fRec164[1]));
			float fTemp266 = fRec163[1] + fSlow715 * fTemp265;
			fRec163[0] = 2.0f * fTemp266 - fRec163[1];
			float fTemp267 = fRec164[1] + fSlow714 * fTemp266;
			fRec164[0] = 2.0f * fTemp267 - fRec164[1];
			float fTemp268 = fTemp264 - (fSlow720 * fRec165[1] + fRec166[1]);
			fRec165[0] = fRec165[1] + fSlow722 * fTemp268;
			float fTemp269 = fRec165[1] + fSlow721 * fTemp268;
			fRec166[0] = fRec166[1] + fSlow723 * fTemp269;
			float fTemp270 = fRec166[1] + fSlow718 * fTemp269;
			float fTemp271 = fSlow719 * fTemp269 + fTemp264 + fSlow724 * fTemp270 - (fRec166[1] + fSlow726 * (fSlow726 * (fSlow727 * fRec167[1] + fRec168[1]) + fSlow57 * fRec167[1]));
			float fTemp272 = fRec167[1] + fSlow728 * fTemp271;
			fRec167[0] = 2.0f * fTemp272 - fRec167[1];
			float fTemp273 = fRec168[1] + fSlow727 * fTemp272;
			fRec168[0] = 2.0f * fTemp273 - fRec168[1];
			float fTemp274 = fTemp270 + fSlow724 * (fTemp264 - (fTemp270 + 1.4142135f * fTemp269)) - fSlow726 * (fSlow726 * (fSlow727 * fRec169[1] + fRec170[1]) + fSlow57 * fRec169[1]);
			float fTemp275 = fRec169[1] + fSlow728 * fTemp274;
			fRec169[0] = 2.0f * fTemp275 - fRec169[1];
			float fTemp276 = fRec170[1] + fSlow727 * fTemp275;
			fRec170[0] = 2.0f * fTemp276 - fRec170[1];
			float fTemp277 = fTemp264 - fSlow737 * (fSlow731 * fRec171[1] + fSlow737 * (fSlow734 * fRec171[1] + fRec172[1]));
			float fTemp278 = fRec171[1] + fSlow736 * fTemp277;
			fRec171[0] = 2.0f * fTemp278 - fRec171[1];
			float fTemp279 = fRec172[1] + fSlow734 * fTemp278;
			fRec172[0] = 2.0f * fTemp279 - fRec172[1];
			float fTemp280 = fTemp264 - fSlow741 * (fSlow741 * (fSlow742 * fRec173[1] + fRec174[1]) + fSlow738 * fRec173[1]);
			float fTemp281 = fRec173[1] + fSlow743 * fTemp280;
			fRec173[0] = 2.0f * fTemp281 - fRec173[1];
			float fTemp282 = fRec174[1] + fSlow742 * fTemp281;
			fRec174[0] = 2.0f * fTemp282 - fRec174[1];
			float fTemp283 = ((iSlow44) ? ((iSlow729) ? fSlow739 * fTemp280 + fSlow741 * (fSlow741 * fTemp282 + fSlow57 * fTemp281) : ((iSlow730) ? fSlow735 * fTemp277 : fSlow733 * fTemp279)) : ((iSlow45) ? fSlow717 * fTemp274 + fSlow726 * (fSlow726 * fTemp276 + fSlow57 * fTemp275) : ((iSlow46) ? fSlow717 * fTemp271 + fSlow726 * (fSlow726 * fTemp273 + fSlow57 * fTemp272) : fSlow59 * fTemp265 + fSlow713 * (fSlow716 * fTemp266 + fSlow713 * fTemp267))));
			float fTemp284 = ((iSlow42) ? fTemp283 : ((iSlow42) ? 0.0f : fTemp283));
			float fTemp285 = fTemp284 - fSlow745 * (fSlow40 * fRec175[1] + fSlow745 * (fSlow746 * fRec175[1] + fRec176[1]));
			float fTemp286 = fRec175[1] + fSlow747 * fTemp285;
			fRec175[0] = 2.0f * fTemp286 - fRec175[1];
			float fTemp287 = fRec176[1] + fSlow746 * fTemp286;
			fRec176[0] = 2.0f * fTemp287 - fRec176[1];
			float fTemp288 = fTemp284 - (fSlow752 * fRec177[1] + fRec178[1]);
			fRec177[0] = fRec177[1] + fSlow754 * fTemp288;
			float fTemp289 = fRec177[1] + fSlow753 * fTemp288;
			fRec178[0] = fRec178[1] + fSlow755 * fTemp289;
			float fTemp290 = fRec178[1] + fSlow750 * fTemp289;
			float fTemp291 = fSlow751 * fTemp289 + fTemp284 + fSlow756 * fTemp290 - (fRec178[1] + fSlow758 * (fSlow758 * (fSlow759 * fRec179[1] + fRec180[1]) + fSlow39 * fRec179[1]));
			float fTemp292 = fRec179[1] + fSlow760 * fTemp291;
			fRec179[0] = 2.0f * fTemp292 - fRec179[1];
			float fTemp293 = fRec180[1] + fSlow759 * fTemp292;
			fRec180[0] = 2.0f * fTemp293 - fRec180[1];
			float fTemp294 = fTemp290 + fSlow756 * (fTemp284 - (fTemp290 + 1.4142135f * fTemp289)) - fSlow758 * (fSlow758 * (fSlow759 * fRec181[1] + fRec182[1]) + fSlow39 * fRec181[1]);
			float fTemp295 = fRec181[1] + fSlow760 * fTemp294;
			fRec181[0] = 2.0f * fTemp295 - fRec181[1];
			float fTemp296 = fRec182[1] + fSlow759 * fTemp295;
			fRec182[0] = 2.0f * fTemp296 - fRec182[1];
			float fTemp297 = fTemp284 - fSlow769 * (fSlow763 * fRec183[1] + fSlow769 * (fSlow766 * fRec183[1] + fRec184[1]));
			float fTemp298 = fRec183[1] + fSlow768 * fTemp297;
			fRec183[0] = 2.0f * fTemp298 - fRec183[1];
			float fTemp299 = fRec184[1] + fSlow766 * fTemp298;
			fRec184[0] = 2.0f * fTemp299 - fRec184[1];
			float fTemp300 = fTemp284 - fSlow773 * (fSlow773 * (fSlow774 * fRec185[1] + fRec186[1]) + fSlow770 * fRec185[1]);
			float fTemp301 = fRec185[1] + fSlow775 * fTemp300;
			fRec185[0] = 2.0f * fTemp301 - fRec185[1];
			float fTemp302 = fRec186[1] + fSlow774 * fTemp301;
			fRec186[0] = 2.0f * fTemp302 - fRec186[1];
			float fTemp303 = ((iSlow26) ? ((iSlow761) ? fSlow771 * fTemp300 + fSlow773 * (fSlow773 * fTemp302 + fSlow39 * fTemp301) : ((iSlow762) ? fSlow767 * fTemp297 : fSlow765 * fTemp299)) : ((iSlow27) ? fSlow749 * fTemp294 + fSlow758 * (fSlow758 * fTemp296 + fSlow39 * fTemp295) : ((iSlow28) ? fSlow749 * fTemp291 + fSlow758 * (fSlow758 * fTemp293 + fSlow39 * fTemp292) : fSlow41 * fTemp285 + fSlow745 * (fSlow748 * fTemp286 + fSlow745 * fTemp287))));
			float fTemp304 = ((iSlow24) ? fTemp303 : ((iSlow24) ? 0.0f : fTemp303));
			float fTemp305 = fTemp304 - fSlow777 * (fSlow22 * fRec187[1] + fSlow777 * (fSlow778 * fRec187[1] + fRec188[1]));
			float fTemp306 = fRec187[1] + fSlow779 * fTemp305;
			fRec187[0] = 2.0f * fTemp306 - fRec187[1];
			float fTemp307 = fRec188[1] + fSlow778 * fTemp306;
			fRec188[0] = 2.0f * fTemp307 - fRec188[1];
			float fTemp308 = fTemp304 - (fSlow784 * fRec189[1] + fRec190[1]);
			fRec189[0] = fRec189[1] + fSlow786 * fTemp308;
			float fTemp309 = fRec189[1] + fSlow785 * fTemp308;
			fRec190[0] = fRec190[1] + fSlow787 * fTemp309;
			float fTemp310 = fRec190[1] + fSlow782 * fTemp309;
			float fTemp311 = fSlow783 * fTemp309 + fTemp304 + fSlow788 * fTemp310 - (fRec190[1] + fSlow790 * (fSlow790 * (fSlow791 * fRec191[1] + fRec192[1]) + fSlow21 * fRec191[1]));
			float fTemp312 = fRec191[1] + fSlow792 * fTemp311;
			fRec191[0] = 2.0f * fTemp312 - fRec191[1];
			float fTemp313 = fRec192[1] + fSlow791 * fTemp312;
			fRec192[0] = 2.0f * fTemp313 - fRec192[1];
			float fTemp314 = fTemp310 + fSlow788 * (fTemp304 - (fTemp310 + 1.4142135f * fTemp309)) - fSlow790 * (fSlow790 * (fSlow791 * fRec193[1] + fRec194[1]) + fSlow21 * fRec193[1]);
			float fTemp315 = fRec193[1] + fSlow792 * fTemp314;
			fRec193[0] = 2.0f * fTemp315 - fRec193[1];
			float fTemp316 = fRec194[1] + fSlow791 * fTemp315;
			fRec194[0] = 2.0f * fTemp316 - fRec194[1];
			float fTemp317 = fTemp304 - fSlow801 * (fSlow795 * fRec195[1] + fSlow801 * (fSlow798 * fRec195[1] + fRec196[1]));
			float fTemp318 = fRec195[1] + fSlow800 * fTemp317;
			fRec195[0] = 2.0f * fTemp318 - fRec195[1];
			float fTemp319 = fRec196[1] + fSlow798 * fTemp318;
			fRec196[0] = 2.0f * fTemp319 - fRec196[1];
			float fTemp320 = fTemp304 - fSlow805 * (fSlow805 * (fSlow806 * fRec197[1] + fRec198[1]) + fSlow802 * fRec197[1]);
			float fTemp321 = fRec197[1] + fSlow807 * fTemp320;
			fRec197[0] = 2.0f * fTemp321 - fRec197[1];
			float fTemp322 = fRec198[1] + fSlow806 * fTemp321;
			fRec198[0] = 2.0f * fTemp322 - fRec198[1];
			float fTemp323 = ((iSlow8) ? ((iSlow793) ? fSlow803 * fTemp320 + fSlow805 * (fSlow805 * fTemp322 + fSlow21 * fTemp321) : ((iSlow794) ? fSlow799 * fTemp317 : fSlow797 * fTemp319)) : ((iSlow9) ? fSlow781 * fTemp314 + fSlow790 * (fSlow790 * fTemp316 + fSlow21 * fTemp315) : ((iSlow10) ? fSlow781 * fTemp311 + fSlow790 * (fSlow790 * fTemp313 + fSlow21 * fTemp312) : fSlow23 * fTemp305 + fSlow777 * (fSlow780 * fTemp306 + fSlow777 * fTemp307))));
			float fTemp324 = ((iSlow6) ? fTemp323 : ((iSlow6) ? 0.0f : fTemp323));
			float fTemp325 = ((iSlow5) ? 0.0f : fTemp324) - fRec199[1];
			fRec199[0] = fRec199[1] + fConst31 * fTemp325;
			float fTemp326 = fConst25 * fTemp325;
			float fTemp327 = fTemp326 - (fConst22 * fRec5[1] + fRec6[1]);
			fRec5[0] = fRec5[1] + fConst24 * fTemp327;
			float fTemp328 = fRec5[1] + fConst23 * fTemp327;
			fRec6[0] = fRec6[1] + fConst32 * fTemp328;
			float fTemp329 = fRec199[1] + fConst30 * fTemp325 - (fConst22 * fRec200[1] + fRec201[1]);
			fRec200[0] = fRec200[1] + fConst24 * fTemp329;
			float fTemp330 = fRec200[1] + fConst23 * fTemp329;
			fRec201[0] = fRec201[1] + fConst32 * fTemp330;
			float fTemp331 = ((iSlow5) ? fTemp324 : fConst21 * fTemp328 + fTemp326 + fSlow808 * (fRec201[1] + fConst20 * fTemp330) - fRec6[1]);
			float fTemp332 = ((iSlow3) ? 0.0f : fTemp331) - fRec202[1];
			fRec202[0] = fRec202[1] + fConst34 * fTemp332;
			float fTemp333 = fConst19 * fTemp332;
			float fTemp334 = fTemp333 - (fConst16 * fRec3[1] + fRec4[1]);
			fRec3[0] = fRec3[1] + fConst18 * fTemp334;
			float fTemp335 = fRec3[1] + fConst17 * fTemp334;
			fRec4[0] = fRec4[1] + fConst35 * fTemp335;
			float fTemp336 = fRec202[1] + fConst33 * fTemp332 - (fConst16 * fRec203[1] + fRec204[1]);
			fRec203[0] = fRec203[1] + fConst18 * fTemp336;
			float fTemp337 = fRec203[1] + fConst17 * fTemp336;
			fRec204[0] = fRec204[1] + fConst35 * fTemp337;
			float fTemp338 = fConst15 * fTemp335 + fTemp333 + 1.3335215f * (fRec204[1] + fConst14 * fTemp337) - (fRec4[1] + fRec2[1]);
			fRec2[0] = fRec2[1] + fConst13 * fTemp338;
			float fTemp339 = fRec2[1] + fConst12 * fTemp338 - (fConst8 * fRec0[1] + fRec1[1]);
			fRec0[0] = fRec0[1] + fConst10 * fTemp339;
			float fTemp340 = fRec0[1] + fConst9 * fTemp339;
			fRec1[0] = fRec1[1] + fConst36 * fTemp340;
			float fTemp341 = fConst11 * fTemp338;
			float fTemp342 = fTemp341 - (fConst8 * fRec205[1] + fRec206[1]);
			fRec205[0] = fRec205[1] + fConst10 * fTemp342;
			float fTemp343 = fRec205[1] + fConst9 * fTemp342;
			fRec206[0] = fRec206[1] + fConst36 * fTemp343;
			float fTemp344 = ((iSlow3) ? fTemp331 : fConst7 * fTemp340 + 1.2589254f * (fTemp341 - (fRec206[1] + fConst7 * fTemp343 + fTemp343)) + fRec1[1]);
			float fTemp345 = ((iSlow2) ? 0.0f : fTemp344) - fConst38 * (fConst38 * (fConst39 * fRec207[1] + fRec208[1]) + fConst5 * fRec207[1]);
			float fTemp346 = fRec207[1] + fConst40 * fTemp345;
			fRec207[0] = 2.0f * fTemp346 - fRec207[1];
			float fTemp347 = fRec208[1] + fConst39 * fTemp346;
			fRec208[0] = 2.0f * fTemp347 - fRec208[1];
			float fTemp348 = ((iSlow2) ? fTemp344 : fConst6 * fTemp345 + fConst38 * (fConst38 * fTemp347 + fConst41 * fTemp346));
			float fTemp349 = fTemp348 - fRec209[1];
			fRec209[0] = fRec209[1] + fConst44 * fTemp349;
			float fTemp350 = std::fabs(fRec209[1] + fConst43 * fTemp349);
			fVec0[0] = fTemp350;
			fRec210[0] = fConst45 * (fRec210[1] + std::min<float>(3.4028235e+38f, fVec0[1] - fTemp350));
			float fTemp351 = fTemp348 * (1.0f + fSlow809 * std::max<float>(0.0f, 0.18f - (fTemp350 + fRec210[0])));
			float fTemp352 = ((iSlow1) ? 0.0f : fTemp351);
			float fTemp353 = fSlow294 * (fTemp2 - fTemp3);
			float fTemp354 = fTemp353 - fSlow297 * (fSlow292 * fRec219[1] + fSlow297 * (fSlow298 * fRec219[1] + fRec220[1]));
			float fTemp355 = fRec219[1] + fSlow299 * fTemp354;
			fRec219[0] = 2.0f * fTemp355 - fRec219[1];
			float fTemp356 = fRec220[1] + fSlow298 * fTemp355;
			fRec220[0] = 2.0f * fTemp356 - fRec220[1];
			float fTemp357 = fTemp353 - (fSlow303 * fRec221[1] + fRec222[1]);
			fRec221[0] = fRec221[1] + fSlow305 * fTemp357;
			float fTemp358 = fRec221[1] + fSlow304 * fTemp357;
			fRec222[0] = fRec222[1] + fSlow306 * fTemp358;
			float fTemp359 = fRec222[1] + fSlow302 * fTemp358;
			float fTemp360 = fTemp353 - (fRec222[1] + fSlow308 * (fSlow308 * (fSlow309 * fRec223[1] + fRec224[1]) + fSlow291 * fRec223[1])) + fSlow311 * fTemp359 + fSlow312 * fTemp358;
			float fTemp361 = fRec223[1] + fSlow310 * fTemp360;
			fRec223[0] = 2.0f * fTemp361 - fRec223[1];
			float fTemp362 = fRec224[1] + fSlow309 * fTemp361;
			fRec224[0] = 2.0f * fTemp362 - fRec224[1];
			float fTemp363 = fTemp359 + fSlow311 * (fTemp353 - (fTemp359 + 1.4142135f * fTemp358)) - fSlow308 * (fSlow308 * (fSlow309 * fRec225[1] + fRec226[1]) + fSlow291 * fRec225[1]);
			float fTemp364 = fRec225[1] + fSlow310 * fTemp363;
			fRec225[0] = 2.0f * fTemp364 - fRec225[1];
			float fTemp365 = fRec226[1] + fSlow309 * fTemp364;
			fRec226[0] = 2.0f * fTemp365 - fRec226[1];
			float fTemp366 = fTemp353 - fSlow321 * (fSlow315 * fRec227[1] + fSlow321 * (fSlow318 * fRec227[1] + fRec228[1]));
			float fTemp367 = fRec227[1] + fSlow320 * fTemp366;
			fRec227[0] = 2.0f * fTemp367 - fRec227[1];
			float fTemp368 = fRec228[1] + fSlow318 * fTemp367;
			fRec228[0] = 2.0f * fTemp368 - fRec228[1];
			float fTemp369 = fTemp353 - fSlow325 * (fSlow325 * (fSlow326 * fRec229[1] + fRec230[1]) + fSlow322 * fRec229[1]);
			float fTemp370 = fRec229[1] + fSlow327 * fTemp369;
			fRec229[0] = 2.0f * fTemp370 - fRec229[1];
			float fTemp371 = fRec230[1] + fSlow326 * fTemp370;
			fRec230[0] = 2.0f * fTemp371 - fRec230[1];
			float fTemp372 = ((iSlow278) ? ((iSlow313) ? fSlow323 * fTemp369 + fSlow325 * (fSlow325 * fTemp371 + fSlow291 * fTemp370) : ((iSlow314) ? fSlow319 * fTemp366 : fSlow317 * fTemp368)) : ((iSlow279) ? fSlow301 * fTemp363 + fSlow308 * (fSlow308 * fTemp365 + fSlow291 * fTemp364) : ((iSlow280) ? fSlow301 * fTemp360 + fSlow308 * (fSlow308 * fTemp362 + fSlow291 * fTemp361) : fSlow293 * fTemp354 + fSlow297 * (fSlow300 * fTemp355 + fSlow297 * fTemp356))));
			float fTemp373 = ((iSlow276) ? fTemp372 : ((iSlow276) ? 0.0f : fTemp372));
			float fTemp374 = fTemp373 - fSlow329 * (fSlow274 * fRec231[1] + fSlow329 * (fSlow330 * fRec231[1] + fRec232[1]));
			float fTemp375 = fRec231[1] + fSlow331 * fTemp374;
			fRec231[0] = 2.0f * fTemp375 - fRec231[1];
			float fTemp376 = fRec232[1] + fSlow330 * fTemp375;
			fRec232[0] = 2.0f * fTemp376 - fRec232[1];
			float fTemp377 = fTemp373 - (fSlow336 * fRec233[1] + fRec234[1]);
			fRec233[0] = fRec233[1] + fSlow338 * fTemp377;
			float fTemp378 = fRec233[1] + fSlow337 * fTemp377;
			fRec234[0] = fRec234[1] + fSlow339 * fTemp378;
			float fTemp379 = fRec234[1] + fSlow334 * fTemp378;
			float fTemp380 = fSlow335 * fTemp378 + fTemp373 + fSlow340 * fTemp379 - (fRec234[1] + fSlow342 * (fSlow342 * (fSlow343 * fRec235[1] + fRec236[1]) + fSlow273 * fRec235[1]));
			float fTemp381 = fRec235[1] + fSlow344 * fTemp380;
			fRec235[0] = 2.0f * fTemp381 - fRec235[1];
			float fTemp382 = fRec236[1] + fSlow343 * fTemp381;
			fRec236[0] = 2.0f * fTemp382 - fRec236[1];
			float fTemp383 = fTemp379 + fSlow340 * (fTemp373 - (fTemp379 + 1.4142135f * fTemp378)) - fSlow342 * (fSlow342 * (fSlow343 * fRec237[1] + fRec238[1]) + fSlow273 * fRec237[1]);
			float fTemp384 = fRec237[1] + fSlow344 * fTemp383;
			fRec237[0] = 2.0f * fTemp384 - fRec237[1];
			float fTemp385 = fRec238[1] + fSlow343 * fTemp384;
			fRec238[0] = 2.0f * fTemp385 - fRec238[1];
			float fTemp386 = fTemp373 - fSlow353 * (fSlow347 * fRec239[1] + fSlow353 * (fSlow350 * fRec239[1] + fRec240[1]));
			float fTemp387 = fRec239[1] + fSlow352 * fTemp386;
			fRec239[0] = 2.0f * fTemp387 - fRec239[1];
			float fTemp388 = fRec240[1] + fSlow350 * fTemp387;
			fRec240[0] = 2.0f * fTemp388 - fRec240[1];
			float fTemp389 = fTemp373 - fSlow357 * (fSlow357 * (fSlow358 * fRec241[1] + fRec242[1]) + fSlow354 * fRec241[1]);
			float fTemp390 = fRec241[1] + fSlow359 * fTemp389;
			fRec241[0] = 2.0f * fTemp390 - fRec241[1];
			float fTemp391 = fRec242[1] + fSlow358 * fTemp390;
			fRec242[0] = 2.0f * fTemp391 - fRec242[1];
			float fTemp392 = ((iSlow260) ? ((iSlow345) ? fSlow355 * fTemp389 + fSlow357 * (fSlow357 * fTemp391 + fSlow273 * fTemp390) : ((iSlow346) ? fSlow351 * fTemp386 : fSlow349 * fTemp388)) : ((iSlow261) ? fSlow333 * fTemp383 + fSlow342 * (fSlow342 * fTemp385 + fSlow273 * fTemp384) : ((iSlow262) ? fSlow333 * fTemp380 + fSlow342 * (fSlow342 * fTemp382 + fSlow273 * fTemp381) : fSlow275 * fTemp374 + fSlow329 * (fSlow332 * fTemp375 + fSlow329 * fTemp376))));
			float fTemp393 = ((iSlow258) ? fTemp392 : ((iSlow258) ? 0.0f : fTemp392));
			float fTemp394 = fTemp393 - fSlow361 * (fSlow256 * fRec243[1] + fSlow361 * (fSlow362 * fRec243[1] + fRec244[1]));
			float fTemp395 = fRec243[1] + fSlow363 * fTemp394;
			fRec243[0] = 2.0f * fTemp395 - fRec243[1];
			float fTemp396 = fRec244[1] + fSlow362 * fTemp395;
			fRec244[0] = 2.0f * fTemp396 - fRec244[1];
			float fTemp397 = fTemp393 - (fSlow368 * fRec245[1] + fRec246[1]);
			fRec245[0] = fRec245[1] + fSlow370 * fTemp397;
			float fTemp398 = fRec245[1] + fSlow369 * fTemp397;
			fRec246[0] = fRec246[1] + fSlow371 * fTemp398;
			float fTemp399 = fRec246[1] + fSlow366 * fTemp398;
			float fTemp400 = fSlow367 * fTemp398 + fTemp393 + fSlow372 * fTemp399 - (fRec246[1] + fSlow374 * (fSlow374 * (fSlow375 * fRec247[1] + fRec248[1]) + fSlow255 * fRec247[1]));
			float fTemp401 = fRec247[1] + fSlow376 * fTemp400;
			fRec247[0] = 2.0f * fTemp401 - fRec247[1];
			float fTemp402 = fRec248[1] + fSlow375 * fTemp401;
			fRec248[0] = 2.0f * fTemp402 - fRec248[1];
			float fTemp403 = fTemp399 + fSlow372 * (fTemp393 - (fTemp399 + 1.4142135f * fTemp398)) - fSlow374 * (fSlow374 * (fSlow375 * fRec249[1] + fRec250[1]) + fSlow255 * fRec249[1]);
			float fTemp404 = fRec249[1] + fSlow376 * fTemp403;
			fRec249[0] = 2.0f * fTemp404 - fRec249[1];
			float fTemp405 = fRec250[1] + fSlow375 * fTemp404;
			fRec250[0] = 2.0f * fTemp405 - fRec250[1];
			float fTemp406 = fTemp393 - fSlow385 * (fSlow379 * fRec251[1] + fSlow385 * (fSlow382 * fRec251[1] + fRec252[1]));
			float fTemp407 = fRec251[1] + fSlow384 * fTemp406;
			fRec251[0] = 2.0f * fTemp407 - fRec251[1];
			float fTemp408 = fRec252[1] + fSlow382 * fTemp407;
			fRec252[0] = 2.0f * fTemp408 - fRec252[1];
			float fTemp409 = fTemp393 - fSlow389 * (fSlow389 * (fSlow390 * fRec253[1] + fRec254[1]) + fSlow386 * fRec253[1]);
			float fTemp410 = fRec253[1] + fSlow391 * fTemp409;
			fRec253[0] = 2.0f * fTemp410 - fRec253[1];
			float fTemp411 = fRec254[1] + fSlow390 * fTemp410;
			fRec254[0] = 2.0f * fTemp411 - fRec254[1];
			float fTemp412 = ((iSlow242) ? ((iSlow377) ? fSlow387 * fTemp409 + fSlow389 * (fSlow389 * fTemp411 + fSlow255 * fTemp410) : ((iSlow378) ? fSlow383 * fTemp406 : fSlow381 * fTemp408)) : ((iSlow243) ? fSlow365 * fTemp403 + fSlow374 * (fSlow374 * fTemp405 + fSlow255 * fTemp404) : ((iSlow244) ? fSlow365 * fTemp400 + fSlow374 * (fSlow374 * fTemp402 + fSlow255 * fTemp401) : fSlow257 * fTemp394 + fSlow361 * (fSlow364 * fTemp395 + fSlow361 * fTemp396))));
			float fTemp413 = ((iSlow240) ? fTemp412 : ((iSlow240) ? 0.0f : fTemp412));
			float fTemp414 = fTemp413 - fSlow393 * (fSlow238 * fRec255[1] + fSlow393 * (fSlow394 * fRec255[1] + fRec256[1]));
			float fTemp415 = fRec255[1] + fSlow395 * fTemp414;
			fRec255[0] = 2.0f * fTemp415 - fRec255[1];
			float fTemp416 = fRec256[1] + fSlow394 * fTemp415;
			fRec256[0] = 2.0f * fTemp416 - fRec256[1];
			float fTemp417 = fTemp413 - (fSlow400 * fRec257[1] + fRec258[1]);
			fRec257[0] = fRec257[1] + fSlow402 * fTemp417;
			float fTemp418 = fRec257[1] + fSlow401 * fTemp417;
			fRec258[0] = fRec258[1] + fSlow403 * fTemp418;
			float fTemp419 = fRec258[1] + fSlow398 * fTemp418;
			float fTemp420 = fSlow399 * fTemp418 + fTemp413 + fSlow404 * fTemp419 - (fRec258[1] + fSlow406 * (fSlow406 * (fSlow407 * fRec259[1] + fRec260[1]) + fSlow237 * fRec259[1]));
			float fTemp421 = fRec259[1] + fSlow408 * fTemp420;
			fRec259[0] = 2.0f * fTemp421 - fRec259[1];
			float fTemp422 = fRec260[1] + fSlow407 * fTemp421;
			fRec260[0] = 2.0f * fTemp422 - fRec260[1];
			float fTemp423 = fTemp419 + fSlow404 * (fTemp413 - (fTemp419 + 1.4142135f * fTemp418)) - fSlow406 * (fSlow406 * (fSlow407 * fRec261[1] + fRec262[1]) + fSlow237 * fRec261[1]);
			float fTemp424 = fRec261[1] + fSlow408 * fTemp423;
			fRec261[0] = 2.0f * fTemp424 - fRec261[1];
			float fTemp425 = fRec262[1] + fSlow407 * fTemp424;
			fRec262[0] = 2.0f * fTemp425 - fRec262[1];
			float fTemp426 = fTemp413 - fSlow417 * (fSlow411 * fRec263[1] + fSlow417 * (fSlow414 * fRec263[1] + fRec264[1]));
			float fTemp427 = fRec263[1] + fSlow416 * fTemp426;
			fRec263[0] = 2.0f * fTemp427 - fRec263[1];
			float fTemp428 = fRec264[1] + fSlow414 * fTemp427;
			fRec264[0] = 2.0f * fTemp428 - fRec264[1];
			float fTemp429 = fTemp413 - fSlow421 * (fSlow421 * (fSlow422 * fRec265[1] + fRec266[1]) + fSlow418 * fRec265[1]);
			float fTemp430 = fRec265[1] + fSlow423 * fTemp429;
			fRec265[0] = 2.0f * fTemp430 - fRec265[1];
			float fTemp431 = fRec266[1] + fSlow422 * fTemp430;
			fRec266[0] = 2.0f * fTemp431 - fRec266[1];
			float fTemp432 = ((iSlow224) ? ((iSlow409) ? fSlow419 * fTemp429 + fSlow421 * (fSlow421 * fTemp431 + fSlow237 * fTemp430) : ((iSlow410) ? fSlow415 * fTemp426 : fSlow413 * fTemp428)) : ((iSlow225) ? fSlow397 * fTemp423 + fSlow406 * (fSlow406 * fTemp425 + fSlow237 * fTemp424) : ((iSlow226) ? fSlow397 * fTemp420 + fSlow406 * (fSlow406 * fTemp422 + fSlow237 * fTemp421) : fSlow239 * fTemp414 + fSlow393 * (fSlow396 * fTemp415 + fSlow393 * fTemp416))));
			float fTemp433 = ((iSlow222) ? fTemp432 : ((iSlow222) ? 0.0f : fTemp432));
			float fTemp434 = fTemp433 - fSlow425 * (fSlow220 * fRec267[1] + fSlow425 * (fSlow426 * fRec267[1] + fRec268[1]));
			float fTemp435 = fRec267[1] + fSlow427 * fTemp434;
			fRec267[0] = 2.0f * fTemp435 - fRec267[1];
			float fTemp436 = fRec268[1] + fSlow426 * fTemp435;
			fRec268[0] = 2.0f * fTemp436 - fRec268[1];
			float fTemp437 = fTemp433 - (fSlow432 * fRec269[1] + fRec270[1]);
			fRec269[0] = fRec269[1] + fSlow434 * fTemp437;
			float fTemp438 = fRec269[1] + fSlow433 * fTemp437;
			fRec270[0] = fRec270[1] + fSlow435 * fTemp438;
			float fTemp439 = fRec270[1] + fSlow430 * fTemp438;
			float fTemp440 = fSlow431 * fTemp438 + fTemp433 + fSlow436 * fTemp439 - (fRec270[1] + fSlow438 * (fSlow438 * (fSlow439 * fRec271[1] + fRec272[1]) + fSlow219 * fRec271[1]));
			float fTemp441 = fRec271[1] + fSlow440 * fTemp440;
			fRec271[0] = 2.0f * fTemp441 - fRec271[1];
			float fTemp442 = fRec272[1] + fSlow439 * fTemp441;
			fRec272[0] = 2.0f * fTemp442 - fRec272[1];
			float fTemp443 = fTemp439 + fSlow436 * (fTemp433 - (fTemp439 + 1.4142135f * fTemp438)) - fSlow438 * (fSlow438 * (fSlow439 * fRec273[1] + fRec274[1]) + fSlow219 * fRec273[1]);
			float fTemp444 = fRec273[1] + fSlow440 * fTemp443;
			fRec273[0] = 2.0f * fTemp444 - fRec273[1];
			float fTemp445 = fRec274[1] + fSlow439 * fTemp444;
			fRec274[0] = 2.0f * fTemp445 - fRec274[1];
			float fTemp446 = fTemp433 - fSlow449 * (fSlow443 * fRec275[1] + fSlow449 * (fSlow446 * fRec275[1] + fRec276[1]));
			float fTemp447 = fRec275[1] + fSlow448 * fTemp446;
			fRec275[0] = 2.0f * fTemp447 - fRec275[1];
			float fTemp448 = fRec276[1] + fSlow446 * fTemp447;
			fRec276[0] = 2.0f * fTemp448 - fRec276[1];
			float fTemp449 = fTemp433 - fSlow453 * (fSlow453 * (fSlow454 * fRec277[1] + fRec278[1]) + fSlow450 * fRec277[1]);
			float fTemp450 = fRec277[1] + fSlow455 * fTemp449;
			fRec277[0] = 2.0f * fTemp450 - fRec277[1];
			float fTemp451 = fRec278[1] + fSlow454 * fTemp450;
			fRec278[0] = 2.0f * fTemp451 - fRec278[1];
			float fTemp452 = ((iSlow206) ? ((iSlow441) ? fSlow451 * fTemp449 + fSlow453 * (fSlow453 * fTemp451 + fSlow219 * fTemp450) : ((iSlow442) ? fSlow447 * fTemp446 : fSlow445 * fTemp448)) : ((iSlow207) ? fSlow429 * fTemp443 + fSlow438 * (fSlow438 * fTemp445 + fSlow219 * fTemp444) : ((iSlow208) ? fSlow429 * fTemp440 + fSlow438 * (fSlow438 * fTemp442 + fSlow219 * fTemp441) : fSlow221 * fTemp434 + fSlow425 * (fSlow428 * fTemp435 + fSlow425 * fTemp436))));
			float fTemp453 = ((iSlow204) ? fTemp452 : ((iSlow204) ? 0.0f : fTemp452));
			float fTemp454 = fTemp453 - fSlow457 * (fSlow202 * fRec279[1] + fSlow457 * (fSlow458 * fRec279[1] + fRec280[1]));
			float fTemp455 = fRec279[1] + fSlow459 * fTemp454;
			fRec279[0] = 2.0f * fTemp455 - fRec279[1];
			float fTemp456 = fRec280[1] + fSlow458 * fTemp455;
			fRec280[0] = 2.0f * fTemp456 - fRec280[1];
			float fTemp457 = fTemp453 - (fSlow464 * fRec281[1] + fRec282[1]);
			fRec281[0] = fRec281[1] + fSlow466 * fTemp457;
			float fTemp458 = fRec281[1] + fSlow465 * fTemp457;
			fRec282[0] = fRec282[1] + fSlow467 * fTemp458;
			float fTemp459 = fRec282[1] + fSlow462 * fTemp458;
			float fTemp460 = fSlow463 * fTemp458 + fTemp453 + fSlow468 * fTemp459 - (fRec282[1] + fSlow470 * (fSlow470 * (fSlow471 * fRec283[1] + fRec284[1]) + fSlow201 * fRec283[1]));
			float fTemp461 = fRec283[1] + fSlow472 * fTemp460;
			fRec283[0] = 2.0f * fTemp461 - fRec283[1];
			float fTemp462 = fRec284[1] + fSlow471 * fTemp461;
			fRec284[0] = 2.0f * fTemp462 - fRec284[1];
			float fTemp463 = fTemp459 + fSlow468 * (fTemp453 - (fTemp459 + 1.4142135f * fTemp458)) - fSlow470 * (fSlow470 * (fSlow471 * fRec285[1] + fRec286[1]) + fSlow201 * fRec285[1]);
			float fTemp464 = fRec285[1] + fSlow472 * fTemp463;
			fRec285[0] = 2.0f * fTemp464 - fRec285[1];
			float fTemp465 = fRec286[1] + fSlow471 * fTemp464;
			fRec286[0] = 2.0f * fTemp465 - fRec286[1];
			float fTemp466 = fTemp453 - fSlow481 * (fSlow475 * fRec287[1] + fSlow481 * (fSlow478 * fRec287[1] + fRec288[1]));
			float fTemp467 = fRec287[1] + fSlow480 * fTemp466;
			fRec287[0] = 2.0f * fTemp467 - fRec287[1];
			float fTemp468 = fRec288[1] + fSlow478 * fTemp467;
			fRec288[0] = 2.0f * fTemp468 - fRec288[1];
			float fTemp469 = fTemp453 - fSlow485 * (fSlow485 * (fSlow486 * fRec289[1] + fRec290[1]) + fSlow482 * fRec289[1]);
			float fTemp470 = fRec289[1] + fSlow487 * fTemp469;
			fRec289[0] = 2.0f * fTemp470 - fRec289[1];
			float fTemp471 = fRec290[1] + fSlow486 * fTemp470;
			fRec290[0] = 2.0f * fTemp471 - fRec290[1];
			float fTemp472 = ((iSlow188) ? ((iSlow473) ? fSlow483 * fTemp469 + fSlow485 * (fSlow485 * fTemp471 + fSlow201 * fTemp470) : ((iSlow474) ? fSlow479 * fTemp466 : fSlow477 * fTemp468)) : ((iSlow189) ? fSlow461 * fTemp463 + fSlow470 * (fSlow470 * fTemp465 + fSlow201 * fTemp464) : ((iSlow190) ? fSlow461 * fTemp460 + fSlow470 * (fSlow470 * fTemp462 + fSlow201 * fTemp461) : fSlow203 * fTemp454 + fSlow457 * (fSlow460 * fTemp455 + fSlow457 * fTemp456))));
			float fTemp473 = ((iSlow186) ? fTemp472 : ((iSlow186) ? 0.0f : fTemp472));
			float fTemp474 = fTemp473 - fSlow489 * (fSlow184 * fRec291[1] + fSlow489 * (fSlow490 * fRec291[1] + fRec292[1]));
			float fTemp475 = fRec291[1] + fSlow491 * fTemp474;
			fRec291[0] = 2.0f * fTemp475 - fRec291[1];
			float fTemp476 = fRec292[1] + fSlow490 * fTemp475;
			fRec292[0] = 2.0f * fTemp476 - fRec292[1];
			float fTemp477 = fTemp473 - (fSlow496 * fRec293[1] + fRec294[1]);
			fRec293[0] = fRec293[1] + fSlow498 * fTemp477;
			float fTemp478 = fRec293[1] + fSlow497 * fTemp477;
			fRec294[0] = fRec294[1] + fSlow499 * fTemp478;
			float fTemp479 = fRec294[1] + fSlow494 * fTemp478;
			float fTemp480 = fSlow495 * fTemp478 + fTemp473 + fSlow500 * fTemp479 - (fRec294[1] + fSlow502 * (fSlow502 * (fSlow503 * fRec295[1] + fRec296[1]) + fSlow183 * fRec295[1]));
			float fTemp481 = fRec295[1] + fSlow504 * fTemp480;
			fRec295[0] = 2.0f * fTemp481 - fRec295[1];
			float fTemp482 = fRec296[1] + fSlow503 * fTemp481;
			fRec296[0] = 2.0f * fTemp482 - fRec296[1];
			float fTemp483 = fTemp479 + fSlow500 * (fTemp473 - (fTemp479 + 1.4142135f * fTemp478)) - fSlow502 * (fSlow502 * (fSlow503 * fRec297[1] + fRec298[1]) + fSlow183 * fRec297[1]);
			float fTemp484 = fRec297[1] + fSlow504 * fTemp483;
			fRec297[0] = 2.0f * fTemp484 - fRec297[1];
			float fTemp485 = fRec298[1] + fSlow503 * fTemp484;
			fRec298[0] = 2.0f * fTemp485 - fRec298[1];
			float fTemp486 = fTemp473 - fSlow513 * (fSlow507 * fRec299[1] + fSlow513 * (fSlow510 * fRec299[1] + fRec300[1]));
			float fTemp487 = fRec299[1] + fSlow512 * fTemp486;
			fRec299[0] = 2.0f * fTemp487 - fRec299[1];
			float fTemp488 = fRec300[1] + fSlow510 * fTemp487;
			fRec300[0] = 2.0f * fTemp488 - fRec300[1];
			float fTemp489 = fTemp473 - fSlow517 * (fSlow517 * (fSlow518 * fRec301[1] + fRec302[1]) + fSlow514 * fRec301[1]);
			float fTemp490 = fRec301[1] + fSlow519 * fTemp489;
			fRec301[0] = 2.0f * fTemp490 - fRec301[1];
			float fTemp491 = fRec302[1] + fSlow518 * fTemp490;
			fRec302[0] = 2.0f * fTemp491 - fRec302[1];
			float fTemp492 = ((iSlow170) ? ((iSlow505) ? fSlow515 * fTemp489 + fSlow517 * (fSlow517 * fTemp491 + fSlow183 * fTemp490) : ((iSlow506) ? fSlow511 * fTemp486 : fSlow509 * fTemp488)) : ((iSlow171) ? fSlow493 * fTemp483 + fSlow502 * (fSlow502 * fTemp485 + fSlow183 * fTemp484) : ((iSlow172) ? fSlow493 * fTemp480 + fSlow502 * (fSlow502 * fTemp482 + fSlow183 * fTemp481) : fSlow185 * fTemp474 + fSlow489 * (fSlow492 * fTemp475 + fSlow489 * fTemp476))));
			float fTemp493 = ((iSlow168) ? fTemp492 : ((iSlow168) ? 0.0f : fTemp492));
			float fTemp494 = fTemp493 - fSlow521 * (fSlow166 * fRec303[1] + fSlow521 * (fSlow522 * fRec303[1] + fRec304[1]));
			float fTemp495 = fRec303[1] + fSlow523 * fTemp494;
			fRec303[0] = 2.0f * fTemp495 - fRec303[1];
			float fTemp496 = fRec304[1] + fSlow522 * fTemp495;
			fRec304[0] = 2.0f * fTemp496 - fRec304[1];
			float fTemp497 = fTemp493 - (fSlow528 * fRec305[1] + fRec306[1]);
			fRec305[0] = fRec305[1] + fSlow530 * fTemp497;
			float fTemp498 = fRec305[1] + fSlow529 * fTemp497;
			fRec306[0] = fRec306[1] + fSlow531 * fTemp498;
			float fTemp499 = fRec306[1] + fSlow526 * fTemp498;
			float fTemp500 = fSlow527 * fTemp498 + fTemp493 + fSlow532 * fTemp499 - (fRec306[1] + fSlow534 * (fSlow534 * (fSlow535 * fRec307[1] + fRec308[1]) + fSlow165 * fRec307[1]));
			float fTemp501 = fRec307[1] + fSlow536 * fTemp500;
			fRec307[0] = 2.0f * fTemp501 - fRec307[1];
			float fTemp502 = fRec308[1] + fSlow535 * fTemp501;
			fRec308[0] = 2.0f * fTemp502 - fRec308[1];
			float fTemp503 = fTemp499 + fSlow532 * (fTemp493 - (fTemp499 + 1.4142135f * fTemp498)) - fSlow534 * (fSlow534 * (fSlow535 * fRec309[1] + fRec310[1]) + fSlow165 * fRec309[1]);
			float fTemp504 = fRec309[1] + fSlow536 * fTemp503;
			fRec309[0] = 2.0f * fTemp504 - fRec309[1];
			float fTemp505 = fRec310[1] + fSlow535 * fTemp504;
			fRec310[0] = 2.0f * fTemp505 - fRec310[1];
			float fTemp506 = fTemp493 - fSlow545 * (fSlow539 * fRec311[1] + fSlow545 * (fSlow542 * fRec311[1] + fRec312[1]));
			float fTemp507 = fRec311[1] + fSlow544 * fTemp506;
			fRec311[0] = 2.0f * fTemp507 - fRec311[1];
			float fTemp508 = fRec312[1] + fSlow542 * fTemp507;
			fRec312[0] = 2.0f * fTemp508 - fRec312[1];
			float fTemp509 = fTemp493 - fSlow549 * (fSlow549 * (fSlow550 * fRec313[1] + fRec314[1]) + fSlow546 * fRec313[1]);
			float fTemp510 = fRec313[1] + fSlow551 * fTemp509;
			fRec313[0] = 2.0f * fTemp510 - fRec313[1];
			float fTemp511 = fRec314[1] + fSlow550 * fTemp510;
			fRec314[0] = 2.0f * fTemp511 - fRec314[1];
			float fTemp512 = ((iSlow152) ? ((iSlow537) ? fSlow547 * fTemp509 + fSlow549 * (fSlow549 * fTemp511 + fSlow165 * fTemp510) : ((iSlow538) ? fSlow543 * fTemp506 : fSlow541 * fTemp508)) : ((iSlow153) ? fSlow525 * fTemp503 + fSlow534 * (fSlow534 * fTemp505 + fSlow165 * fTemp504) : ((iSlow154) ? fSlow525 * fTemp500 + fSlow534 * (fSlow534 * fTemp502 + fSlow165 * fTemp501) : fSlow167 * fTemp494 + fSlow521 * (fSlow524 * fTemp495 + fSlow521 * fTemp496))));
			float fTemp513 = ((iSlow150) ? fTemp512 : ((iSlow150) ? 0.0f : fTemp512));
			float fTemp514 = fTemp513 - fSlow553 * (fSlow148 * fRec315[1] + fSlow553 * (fSlow554 * fRec315[1] + fRec316[1]));
			float fTemp515 = fRec315[1] + fSlow555 * fTemp514;
			fRec315[0] = 2.0f * fTemp515 - fRec315[1];
			float fTemp516 = fRec316[1] + fSlow554 * fTemp515;
			fRec316[0] = 2.0f * fTemp516 - fRec316[1];
			float fTemp517 = fTemp513 - (fSlow560 * fRec317[1] + fRec318[1]);
			fRec317[0] = fRec317[1] + fSlow562 * fTemp517;
			float fTemp518 = fRec317[1] + fSlow561 * fTemp517;
			fRec318[0] = fRec318[1] + fSlow563 * fTemp518;
			float fTemp519 = fRec318[1] + fSlow558 * fTemp518;
			float fTemp520 = fSlow559 * fTemp518 + fTemp513 + fSlow564 * fTemp519 - (fRec318[1] + fSlow566 * (fSlow566 * (fSlow567 * fRec319[1] + fRec320[1]) + fSlow147 * fRec319[1]));
			float fTemp521 = fRec319[1] + fSlow568 * fTemp520;
			fRec319[0] = 2.0f * fTemp521 - fRec319[1];
			float fTemp522 = fRec320[1] + fSlow567 * fTemp521;
			fRec320[0] = 2.0f * fTemp522 - fRec320[1];
			float fTemp523 = fTemp519 + fSlow564 * (fTemp513 - (fTemp519 + 1.4142135f * fTemp518)) - fSlow566 * (fSlow566 * (fSlow567 * fRec321[1] + fRec322[1]) + fSlow147 * fRec321[1]);
			float fTemp524 = fRec321[1] + fSlow568 * fTemp523;
			fRec321[0] = 2.0f * fTemp524 - fRec321[1];
			float fTemp525 = fRec322[1] + fSlow567 * fTemp524;
			fRec322[0] = 2.0f * fTemp525 - fRec322[1];
			float fTemp526 = fTemp513 - fSlow577 * (fSlow571 * fRec323[1] + fSlow577 * (fSlow574 * fRec323[1] + fRec324[1]));
			float fTemp527 = fRec323[1] + fSlow576 * fTemp526;
			fRec323[0] = 2.0f * fTemp527 - fRec323[1];
			float fTemp528 = fRec324[1] + fSlow574 * fTemp527;
			fRec324[0] = 2.0f * fTemp528 - fRec324[1];
			float fTemp529 = fTemp513 - fSlow581 * (fSlow581 * (fSlow582 * fRec325[1] + fRec326[1]) + fSlow578 * fRec325[1]);
			float fTemp530 = fRec325[1] + fSlow583 * fTemp529;
			fRec325[0] = 2.0f * fTemp530 - fRec325[1];
			float fTemp531 = fRec326[1] + fSlow582 * fTemp530;
			fRec326[0] = 2.0f * fTemp531 - fRec326[1];
			float fTemp532 = ((iSlow134) ? ((iSlow569) ? fSlow579 * fTemp529 + fSlow581 * (fSlow581 * fTemp531 + fSlow147 * fTemp530) : ((iSlow570) ? fSlow575 * fTemp526 : fSlow573 * fTemp528)) : ((iSlow135) ? fSlow557 * fTemp523 + fSlow566 * (fSlow566 * fTemp525 + fSlow147 * fTemp524) : ((iSlow136) ? fSlow557 * fTemp520 + fSlow566 * (fSlow566 * fTemp522 + fSlow147 * fTemp521) : fSlow149 * fTemp514 + fSlow553 * (fSlow556 * fTemp515 + fSlow553 * fTemp516))));
			float fTemp533 = ((iSlow132) ? fTemp532 : ((iSlow132) ? 0.0f : fTemp532));
			float fTemp534 = fTemp533 - fSlow585 * (fSlow130 * fRec327[1] + fSlow585 * (fSlow586 * fRec327[1] + fRec328[1]));
			float fTemp535 = fRec327[1] + fSlow587 * fTemp534;
			fRec327[0] = 2.0f * fTemp535 - fRec327[1];
			float fTemp536 = fRec328[1] + fSlow586 * fTemp535;
			fRec328[0] = 2.0f * fTemp536 - fRec328[1];
			float fTemp537 = fTemp533 - (fSlow592 * fRec329[1] + fRec330[1]);
			fRec329[0] = fRec329[1] + fSlow594 * fTemp537;
			float fTemp538 = fRec329[1] + fSlow593 * fTemp537;
			fRec330[0] = fRec330[1] + fSlow595 * fTemp538;
			float fTemp539 = fRec330[1] + fSlow590 * fTemp538;
			float fTemp540 = fSlow591 * fTemp538 + fTemp533 + fSlow596 * fTemp539 - (fRec330[1] + fSlow598 * (fSlow598 * (fSlow599 * fRec331[1] + fRec332[1]) + fSlow129 * fRec331[1]));
			float fTemp541 = fRec331[1] + fSlow600 * fTemp540;
			fRec331[0] = 2.0f * fTemp541 - fRec331[1];
			float fTemp542 = fRec332[1] + fSlow599 * fTemp541;
			fRec332[0] = 2.0f * fTemp542 - fRec332[1];
			float fTemp543 = fTemp539 + fSlow596 * (fTemp533 - (fTemp539 + 1.4142135f * fTemp538)) - fSlow598 * (fSlow598 * (fSlow599 * fRec333[1] + fRec334[1]) + fSlow129 * fRec333[1]);
			float fTemp544 = fRec333[1] + fSlow600 * fTemp543;
			fRec333[0] = 2.0f * fTemp544 - fRec333[1];
			float fTemp545 = fRec334[1] + fSlow599 * fTemp544;
			fRec334[0] = 2.0f * fTemp545 - fRec334[1];
			float fTemp546 = fTemp533 - fSlow609 * (fSlow603 * fRec335[1] + fSlow609 * (fSlow606 * fRec335[1] + fRec336[1]));
			float fTemp547 = fRec335[1] + fSlow608 * fTemp546;
			fRec335[0] = 2.0f * fTemp547 - fRec335[1];
			float fTemp548 = fRec336[1] + fSlow606 * fTemp547;
			fRec336[0] = 2.0f * fTemp548 - fRec336[1];
			float fTemp549 = fTemp533 - fSlow613 * (fSlow613 * (fSlow614 * fRec337[1] + fRec338[1]) + fSlow610 * fRec337[1]);
			float fTemp550 = fRec337[1] + fSlow615 * fTemp549;
			fRec337[0] = 2.0f * fTemp550 - fRec337[1];
			float fTemp551 = fRec338[1] + fSlow614 * fTemp550;
			fRec338[0] = 2.0f * fTemp551 - fRec338[1];
			float fTemp552 = ((iSlow116) ? ((iSlow601) ? fSlow611 * fTemp549 + fSlow613 * (fSlow613 * fTemp551 + fSlow129 * fTemp550) : ((iSlow602) ? fSlow607 * fTemp546 : fSlow605 * fTemp548)) : ((iSlow117) ? fSlow589 * fTemp543 + fSlow598 * (fSlow598 * fTemp545 + fSlow129 * fTemp544) : ((iSlow118) ? fSlow589 * fTemp540 + fSlow598 * (fSlow598 * fTemp542 + fSlow129 * fTemp541) : fSlow131 * fTemp534 + fSlow585 * (fSlow588 * fTemp535 + fSlow585 * fTemp536))));
			float fTemp553 = ((iSlow114) ? fTemp552 : ((iSlow114) ? 0.0f : fTemp552));
			float fTemp554 = fTemp553 - fSlow617 * (fSlow112 * fRec339[1] + fSlow617 * (fSlow618 * fRec339[1] + fRec340[1]));
			float fTemp555 = fRec339[1] + fSlow619 * fTemp554;
			fRec339[0] = 2.0f * fTemp555 - fRec339[1];
			float fTemp556 = fRec340[1] + fSlow618 * fTemp555;
			fRec340[0] = 2.0f * fTemp556 - fRec340[1];
			float fTemp557 = fTemp553 - (fSlow624 * fRec341[1] + fRec342[1]);
			fRec341[0] = fRec341[1] + fSlow626 * fTemp557;
			float fTemp558 = fRec341[1] + fSlow625 * fTemp557;
			fRec342[0] = fRec342[1] + fSlow627 * fTemp558;
			float fTemp559 = fRec342[1] + fSlow622 * fTemp558;
			float fTemp560 = fSlow623 * fTemp558 + fTemp553 + fSlow628 * fTemp559 - (fRec342[1] + fSlow630 * (fSlow630 * (fSlow631 * fRec343[1] + fRec344[1]) + fSlow111 * fRec343[1]));
			float fTemp561 = fRec343[1] + fSlow632 * fTemp560;
			fRec343[0] = 2.0f * fTemp561 - fRec343[1];
			float fTemp562 = fRec344[1] + fSlow631 * fTemp561;
			fRec344[0] = 2.0f * fTemp562 - fRec344[1];
			float fTemp563 = fTemp559 + fSlow628 * (fTemp553 - (fTemp559 + 1.4142135f * fTemp558)) - fSlow630 * (fSlow630 * (fSlow631 * fRec345[1] + fRec346[1]) + fSlow111 * fRec345[1]);
			float fTemp564 = fRec345[1] + fSlow632 * fTemp563;
			fRec345[0] = 2.0f * fTemp564 - fRec345[1];
			float fTemp565 = fRec346[1] + fSlow631 * fTemp564;
			fRec346[0] = 2.0f * fTemp565 - fRec346[1];
			float fTemp566 = fTemp553 - fSlow641 * (fSlow635 * fRec347[1] + fSlow641 * (fSlow638 * fRec347[1] + fRec348[1]));
			float fTemp567 = fRec347[1] + fSlow640 * fTemp566;
			fRec347[0] = 2.0f * fTemp567 - fRec347[1];
			float fTemp568 = fRec348[1] + fSlow638 * fTemp567;
			fRec348[0] = 2.0f * fTemp568 - fRec348[1];
			float fTemp569 = fTemp553 - fSlow645 * (fSlow645 * (fSlow646 * fRec349[1] + fRec350[1]) + fSlow642 * fRec349[1]);
			float fTemp570 = fRec349[1] + fSlow647 * fTemp569;
			fRec349[0] = 2.0f * fTemp570 - fRec349[1];
			float fTemp571 = fRec350[1] + fSlow646 * fTemp570;
			fRec350[0] = 2.0f * fTemp571 - fRec350[1];
			float fTemp572 = ((iSlow98) ? ((iSlow633) ? fSlow643 * fTemp569 + fSlow645 * (fSlow645 * fTemp571 + fSlow111 * fTemp570) : ((iSlow634) ? fSlow639 * fTemp566 : fSlow637 * fTemp568)) : ((iSlow99) ? fSlow621 * fTemp563 + fSlow630 * (fSlow630 * fTemp565 + fSlow111 * fTemp564) : ((iSlow100) ? fSlow621 * fTemp560 + fSlow630 * (fSlow630 * fTemp562 + fSlow111 * fTemp561) : fSlow113 * fTemp554 + fSlow617 * (fSlow620 * fTemp555 + fSlow617 * fTemp556))));
			float fTemp573 = ((iSlow96) ? fTemp572 : ((iSlow96) ? 0.0f : fTemp572));
			float fTemp574 = fTemp573 - fSlow649 * (fSlow94 * fRec351[1] + fSlow649 * (fSlow650 * fRec351[1] + fRec352[1]));
			float fTemp575 = fRec351[1] + fSlow651 * fTemp574;
			fRec351[0] = 2.0f * fTemp575 - fRec351[1];
			float fTemp576 = fRec352[1] + fSlow650 * fTemp575;
			fRec352[0] = 2.0f * fTemp576 - fRec352[1];
			float fTemp577 = fTemp573 - (fSlow656 * fRec353[1] + fRec354[1]);
			fRec353[0] = fRec353[1] + fSlow658 * fTemp577;
			float fTemp578 = fRec353[1] + fSlow657 * fTemp577;
			fRec354[0] = fRec354[1] + fSlow659 * fTemp578;
			float fTemp579 = fRec354[1] + fSlow654 * fTemp578;
			float fTemp580 = fSlow655 * fTemp578 + fTemp573 + fSlow660 * fTemp579 - (fRec354[1] + fSlow662 * (fSlow662 * (fSlow663 * fRec355[1] + fRec356[1]) + fSlow93 * fRec355[1]));
			float fTemp581 = fRec355[1] + fSlow664 * fTemp580;
			fRec355[0] = 2.0f * fTemp581 - fRec355[1];
			float fTemp582 = fRec356[1] + fSlow663 * fTemp581;
			fRec356[0] = 2.0f * fTemp582 - fRec356[1];
			float fTemp583 = fTemp579 + fSlow660 * (fTemp573 - (fTemp579 + 1.4142135f * fTemp578)) - fSlow662 * (fSlow662 * (fSlow663 * fRec357[1] + fRec358[1]) + fSlow93 * fRec357[1]);
			float fTemp584 = fRec357[1] + fSlow664 * fTemp583;
			fRec357[0] = 2.0f * fTemp584 - fRec357[1];
			float fTemp585 = fRec358[1] + fSlow663 * fTemp584;
			fRec358[0] = 2.0f * fTemp585 - fRec358[1];
			float fTemp586 = fTemp573 - fSlow673 * (fSlow667 * fRec359[1] + fSlow673 * (fSlow670 * fRec359[1] + fRec360[1]));
			float fTemp587 = fRec359[1] + fSlow672 * fTemp586;
			fRec359[0] = 2.0f * fTemp587 - fRec359[1];
			float fTemp588 = fRec360[1] + fSlow670 * fTemp587;
			fRec360[0] = 2.0f * fTemp588 - fRec360[1];
			float fTemp589 = fTemp573 - fSlow677 * (fSlow677 * (fSlow678 * fRec361[1] + fRec362[1]) + fSlow674 * fRec361[1]);
			float fTemp590 = fRec361[1] + fSlow679 * fTemp589;
			fRec361[0] = 2.0f * fTemp590 - fRec361[1];
			float fTemp591 = fRec362[1] + fSlow678 * fTemp590;
			fRec362[0] = 2.0f * fTemp591 - fRec362[1];
			float fTemp592 = ((iSlow80) ? ((iSlow665) ? fSlow675 * fTemp589 + fSlow677 * (fSlow677 * fTemp591 + fSlow93 * fTemp590) : ((iSlow666) ? fSlow671 * fTemp586 : fSlow669 * fTemp588)) : ((iSlow81) ? fSlow653 * fTemp583 + fSlow662 * (fSlow662 * fTemp585 + fSlow93 * fTemp584) : ((iSlow82) ? fSlow653 * fTemp580 + fSlow662 * (fSlow662 * fTemp582 + fSlow93 * fTemp581) : fSlow95 * fTemp574 + fSlow649 * (fSlow652 * fTemp575 + fSlow649 * fTemp576))));
			float fTemp593 = ((iSlow78) ? fTemp592 : ((iSlow78) ? 0.0f : fTemp592));
			float fTemp594 = fTemp593 - fSlow681 * (fSlow76 * fRec363[1] + fSlow681 * (fSlow682 * fRec363[1] + fRec364[1]));
			float fTemp595 = fRec363[1] + fSlow683 * fTemp594;
			fRec363[0] = 2.0f * fTemp595 - fRec363[1];
			float fTemp596 = fRec364[1] + fSlow682 * fTemp595;
			fRec364[0] = 2.0f * fTemp596 - fRec364[1];
			float fTemp597 = fTemp593 - (fSlow688 * fRec365[1] + fRec366[1]);
			fRec365[0] = fRec365[1] + fSlow690 * fTemp597;
			float fTemp598 = fRec365[1] + fSlow689 * fTemp597;
			fRec366[0] = fRec366[1] + fSlow691 * fTemp598;
			float fTemp599 = fRec366[1] + fSlow686 * fTemp598;
			float fTemp600 = fSlow687 * fTemp598 + fTemp593 + fSlow692 * fTemp599 - (fRec366[1] + fSlow694 * (fSlow694 * (fSlow695 * fRec367[1] + fRec368[1]) + fSlow75 * fRec367[1]));
			float fTemp601 = fRec367[1] + fSlow696 * fTemp600;
			fRec367[0] = 2.0f * fTemp601 - fRec367[1];
			float fTemp602 = fRec368[1] + fSlow695 * fTemp601;
			fRec368[0] = 2.0f * fTemp602 - fRec368[1];
			float fTemp603 = fTemp599 + fSlow692 * (fTemp593 - (fTemp599 + 1.4142135f * fTemp598)) - fSlow694 * (fSlow694 * (fSlow695 * fRec369[1] + fRec370[1]) + fSlow75 * fRec369[1]);
			float fTemp604 = fRec369[1] + fSlow696 * fTemp603;
			fRec369[0] = 2.0f * fTemp604 - fRec369[1];
			float fTemp605 = fRec370[1] + fSlow695 * fTemp604;
			fRec370[0] = 2.0f * fTemp605 - fRec370[1];
			float fTemp606 = fTemp593 - fSlow705 * (fSlow699 * fRec371[1] + fSlow705 * (fSlow702 * fRec371[1] + fRec372[1]));
			float fTemp607 = fRec371[1] + fSlow704 * fTemp606;
			fRec371[0] = 2.0f * fTemp607 - fRec371[1];
			float fTemp608 = fRec372[1] + fSlow702 * fTemp607;
			fRec372[0] = 2.0f * fTemp608 - fRec372[1];
			float fTemp609 = fTemp593 - fSlow709 * (fSlow709 * (fSlow710 * fRec373[1] + fRec374[1]) + fSlow706 * fRec373[1]);
			float fTemp610 = fRec373[1] + fSlow711 * fTemp609;
			fRec373[0] = 2.0f * fTemp610 - fRec373[1];
			float fTemp611 = fRec374[1] + fSlow710 * fTemp610;
			fRec374[0] = 2.0f * fTemp611 - fRec374[1];
			float fTemp612 = ((iSlow62) ? ((iSlow697) ? fSlow707 * fTemp609 + fSlow709 * (fSlow709 * fTemp611 + fSlow75 * fTemp610) : ((iSlow698) ? fSlow703 * fTemp606 : fSlow701 * fTemp608)) : ((iSlow63) ? fSlow685 * fTemp603 + fSlow694 * (fSlow694 * fTemp605 + fSlow75 * fTemp604) : ((iSlow64) ? fSlow685 * fTemp600 + fSlow694 * (fSlow694 * fTemp602 + fSlow75 * fTemp601) : fSlow77 * fTemp594 + fSlow681 * (fSlow684 * fTemp595 + fSlow681 * fTemp596))));
			float fTemp613 = ((iSlow60) ? fTemp612 : ((iSlow60) ? 0.0f : fTemp612));
			float fTemp614 = fTemp613 - fSlow713 * (fSlow58 * fRec375[1] + fSlow713 * (fSlow714 * fRec375[1] + fRec376[1]));
			float fTemp615 = fRec375[1] + fSlow715 * fTemp614;
			fRec375[0] = 2.0f * fTemp615 - fRec375[1];
			float fTemp616 = fRec376[1] + fSlow714 * fTemp615;
			fRec376[0] = 2.0f * fTemp616 - fRec376[1];
			float fTemp617 = fTemp613 - (fSlow720 * fRec377[1] + fRec378[1]);
			fRec377[0] = fRec377[1] + fSlow722 * fTemp617;
			float fTemp618 = fRec377[1] + fSlow721 * fTemp617;
			fRec378[0] = fRec378[1] + fSlow723 * fTemp618;
			float fTemp619 = fRec378[1] + fSlow718 * fTemp618;
			float fTemp620 = fSlow719 * fTemp618 + fTemp613 + fSlow724 * fTemp619 - (fRec378[1] + fSlow726 * (fSlow726 * (fSlow727 * fRec379[1] + fRec380[1]) + fSlow57 * fRec379[1]));
			float fTemp621 = fRec379[1] + fSlow728 * fTemp620;
			fRec379[0] = 2.0f * fTemp621 - fRec379[1];
			float fTemp622 = fRec380[1] + fSlow727 * fTemp621;
			fRec380[0] = 2.0f * fTemp622 - fRec380[1];
			float fTemp623 = fTemp619 + fSlow724 * (fTemp613 - (fTemp619 + 1.4142135f * fTemp618)) - fSlow726 * (fSlow726 * (fSlow727 * fRec381[1] + fRec382[1]) + fSlow57 * fRec381[1]);
			float fTemp624 = fRec381[1] + fSlow728 * fTemp623;
			fRec381[0] = 2.0f * fTemp624 - fRec381[1];
			float fTemp625 = fRec382[1] + fSlow727 * fTemp624;
			fRec382[0] = 2.0f * fTemp625 - fRec382[1];
			float fTemp626 = fTemp613 - fSlow737 * (fSlow731 * fRec383[1] + fSlow737 * (fSlow734 * fRec383[1] + fRec384[1]));
			float fTemp627 = fRec383[1] + fSlow736 * fTemp626;
			fRec383[0] = 2.0f * fTemp627 - fRec383[1];
			float fTemp628 = fRec384[1] + fSlow734 * fTemp627;
			fRec384[0] = 2.0f * fTemp628 - fRec384[1];
			float fTemp629 = fTemp613 - fSlow741 * (fSlow741 * (fSlow742 * fRec385[1] + fRec386[1]) + fSlow738 * fRec385[1]);
			float fTemp630 = fRec385[1] + fSlow743 * fTemp629;
			fRec385[0] = 2.0f * fTemp630 - fRec385[1];
			float fTemp631 = fRec386[1] + fSlow742 * fTemp630;
			fRec386[0] = 2.0f * fTemp631 - fRec386[1];
			float fTemp632 = ((iSlow44) ? ((iSlow729) ? fSlow739 * fTemp629 + fSlow741 * (fSlow741 * fTemp631 + fSlow57 * fTemp630) : ((iSlow730) ? fSlow735 * fTemp626 : fSlow733 * fTemp628)) : ((iSlow45) ? fSlow717 * fTemp623 + fSlow726 * (fSlow726 * fTemp625 + fSlow57 * fTemp624) : ((iSlow46) ? fSlow717 * fTemp620 + fSlow726 * (fSlow726 * fTemp622 + fSlow57 * fTemp621) : fSlow59 * fTemp614 + fSlow713 * (fSlow716 * fTemp615 + fSlow713 * fTemp616))));
			float fTemp633 = ((iSlow42) ? fTemp632 : ((iSlow42) ? 0.0f : fTemp632));
			float fTemp634 = fTemp633 - fSlow745 * (fSlow40 * fRec387[1] + fSlow745 * (fSlow746 * fRec387[1] + fRec388[1]));
			float fTemp635 = fRec387[1] + fSlow747 * fTemp634;
			fRec387[0] = 2.0f * fTemp635 - fRec387[1];
			float fTemp636 = fRec388[1] + fSlow746 * fTemp635;
			fRec388[0] = 2.0f * fTemp636 - fRec388[1];
			float fTemp637 = fTemp633 - (fSlow752 * fRec389[1] + fRec390[1]);
			fRec389[0] = fRec389[1] + fSlow754 * fTemp637;
			float fTemp638 = fRec389[1] + fSlow753 * fTemp637;
			fRec390[0] = fRec390[1] + fSlow755 * fTemp638;
			float fTemp639 = fRec390[1] + fSlow750 * fTemp638;
			float fTemp640 = fSlow751 * fTemp638 + fTemp633 + fSlow756 * fTemp639 - (fRec390[1] + fSlow758 * (fSlow758 * (fSlow759 * fRec391[1] + fRec392[1]) + fSlow39 * fRec391[1]));
			float fTemp641 = fRec391[1] + fSlow760 * fTemp640;
			fRec391[0] = 2.0f * fTemp641 - fRec391[1];
			float fTemp642 = fRec392[1] + fSlow759 * fTemp641;
			fRec392[0] = 2.0f * fTemp642 - fRec392[1];
			float fTemp643 = fTemp639 + fSlow756 * (fTemp633 - (fTemp639 + 1.4142135f * fTemp638)) - fSlow758 * (fSlow758 * (fSlow759 * fRec393[1] + fRec394[1]) + fSlow39 * fRec393[1]);
			float fTemp644 = fRec393[1] + fSlow760 * fTemp643;
			fRec393[0] = 2.0f * fTemp644 - fRec393[1];
			float fTemp645 = fRec394[1] + fSlow759 * fTemp644;
			fRec394[0] = 2.0f * fTemp645 - fRec394[1];
			float fTemp646 = fTemp633 - fSlow769 * (fSlow763 * fRec395[1] + fSlow769 * (fSlow766 * fRec395[1] + fRec396[1]));
			float fTemp647 = fRec395[1] + fSlow768 * fTemp646;
			fRec395[0] = 2.0f * fTemp647 - fRec395[1];
			float fTemp648 = fRec396[1] + fSlow766 * fTemp647;
			fRec396[0] = 2.0f * fTemp648 - fRec396[1];
			float fTemp649 = fTemp633 - fSlow773 * (fSlow773 * (fSlow774 * fRec397[1] + fRec398[1]) + fSlow770 * fRec397[1]);
			float fTemp650 = fRec397[1] + fSlow775 * fTemp649;
			fRec397[0] = 2.0f * fTemp650 - fRec397[1];
			float fTemp651 = fRec398[1] + fSlow774 * fTemp650;
			fRec398[0] = 2.0f * fTemp651 - fRec398[1];
			float fTemp652 = ((iSlow26) ? ((iSlow761) ? fSlow771 * fTemp649 + fSlow773 * (fSlow773 * fTemp651 + fSlow39 * fTemp650) : ((iSlow762) ? fSlow767 * fTemp646 : fSlow765 * fTemp648)) : ((iSlow27) ? fSlow749 * fTemp643 + fSlow758 * (fSlow758 * fTemp645 + fSlow39 * fTemp644) : ((iSlow28) ? fSlow749 * fTemp640 + fSlow758 * (fSlow758 * fTemp642 + fSlow39 * fTemp641) : fSlow41 * fTemp634 + fSlow745 * (fSlow748 * fTemp635 + fSlow745 * fTemp636))));
			float fTemp653 = ((iSlow24) ? fTemp652 : ((iSlow24) ? 0.0f : fTemp652));
			float fTemp654 = fTemp653 - fSlow777 * (fSlow22 * fRec399[1] + fSlow777 * (fSlow778 * fRec399[1] + fRec400[1]));
			float fTemp655 = fRec399[1] + fSlow779 * fTemp654;
			fRec399[0] = 2.0f * fTemp655 - fRec399[1];
			float fTemp656 = fRec400[1] + fSlow778 * fTemp655;
			fRec400[0] = 2.0f * fTemp656 - fRec400[1];
			float fTemp657 = fTemp653 - (fSlow784 * fRec401[1] + fRec402[1]);
			fRec401[0] = fRec401[1] + fSlow786 * fTemp657;
			float fTemp658 = fRec401[1] + fSlow785 * fTemp657;
			fRec402[0] = fRec402[1] + fSlow787 * fTemp658;
			float fTemp659 = fRec402[1] + fSlow782 * fTemp658;
			float fTemp660 = fSlow783 * fTemp658 + fTemp653 + fSlow788 * fTemp659 - (fRec402[1] + fSlow790 * (fSlow790 * (fSlow791 * fRec403[1] + fRec404[1]) + fSlow21 * fRec403[1]));
			float fTemp661 = fRec403[1] + fSlow792 * fTemp660;
			fRec403[0] = 2.0f * fTemp661 - fRec403[1];
			float fTemp662 = fRec404[1] + fSlow791 * fTemp661;
			fRec404[0] = 2.0f * fTemp662 - fRec404[1];
			float fTemp663 = fTemp659 + fSlow788 * (fTemp653 - (fTemp659 + 1.4142135f * fTemp658)) - fSlow790 * (fSlow790 * (fSlow791 * fRec405[1] + fRec406[1]) + fSlow21 * fRec405[1]);
			float fTemp664 = fRec405[1] + fSlow792 * fTemp663;
			fRec405[0] = 2.0f * fTemp664 - fRec405[1];
			float fTemp665 = fRec406[1] + fSlow791 * fTemp664;
			fRec406[0] = 2.0f * fTemp665 - fRec406[1];
			float fTemp666 = fTemp653 - fSlow801 * (fSlow795 * fRec407[1] + fSlow801 * (fSlow798 * fRec407[1] + fRec408[1]));
			float fTemp667 = fRec407[1] + fSlow800 * fTemp666;
			fRec407[0] = 2.0f * fTemp667 - fRec407[1];
			float fTemp668 = fRec408[1] + fSlow798 * fTemp667;
			fRec408[0] = 2.0f * fTemp668 - fRec408[1];
			float fTemp669 = fTemp653 - fSlow805 * (fSlow805 * (fSlow806 * fRec409[1] + fRec410[1]) + fSlow802 * fRec409[1]);
			float fTemp670 = fRec409[1] + fSlow807 * fTemp669;
			fRec409[0] = 2.0f * fTemp670 - fRec409[1];
			float fTemp671 = fRec410[1] + fSlow806 * fTemp670;
			fRec410[0] = 2.0f * fTemp671 - fRec410[1];
			float fTemp672 = ((iSlow8) ? ((iSlow793) ? fSlow803 * fTemp669 + fSlow805 * (fSlow805 * fTemp671 + fSlow21 * fTemp670) : ((iSlow794) ? fSlow799 * fTemp666 : fSlow797 * fTemp668)) : ((iSlow9) ? fSlow781 * fTemp663 + fSlow790 * (fSlow790 * fTemp665 + fSlow21 * fTemp664) : ((iSlow10) ? fSlow781 * fTemp660 + fSlow790 * (fSlow790 * fTemp662 + fSlow21 * fTemp661) : fSlow23 * fTemp654 + fSlow777 * (fSlow780 * fTemp655 + fSlow777 * fTemp656))));
			float fTemp673 = ((iSlow6) ? fTemp672 : ((iSlow6) ? 0.0f : fTemp672));
			float fTemp674 = ((iSlow5) ? 0.0f : fTemp673) - fRec411[1];
			fRec411[0] = fRec411[1] + fConst31 * fTemp674;
			float fTemp675 = fConst25 * fTemp674;
			float fTemp676 = fTemp675 - (fConst22 * fRec217[1] + fRec218[1]);
			fRec217[0] = fRec217[1] + fConst24 * fTemp676;
			float fTemp677 = fRec217[1] + fConst23 * fTemp676;
			fRec218[0] = fRec218[1] + fConst32 * fTemp677;
			float fTemp678 = fRec411[1] + fConst30 * fTemp674 - (fConst22 * fRec412[1] + fRec413[1]);
			fRec412[0] = fRec412[1] + fConst24 * fTemp678;
			float fTemp679 = fRec412[1] + fConst23 * fTemp678;
			fRec413[0] = fRec413[1] + fConst32 * fTemp679;
			float fTemp680 = ((iSlow5) ? fTemp673 : fConst21 * fTemp677 + fTemp675 + fSlow808 * (fRec413[1] + fConst20 * fTemp679) - fRec218[1]);
			float fTemp681 = ((iSlow3) ? 0.0f : fTemp680) - fRec414[1];
			fRec414[0] = fRec414[1] + fConst34 * fTemp681;
			float fTemp682 = fConst19 * fTemp681;
			float fTemp683 = fTemp682 - (fConst16 * fRec215[1] + fRec216[1]);
			fRec215[0] = fRec215[1] + fConst18 * fTemp683;
			float fTemp684 = fRec215[1] + fConst17 * fTemp683;
			fRec216[0] = fRec216[1] + fConst35 * fTemp684;
			float fTemp685 = fRec414[1] + fConst33 * fTemp681 - (fConst16 * fRec415[1] + fRec416[1]);
			fRec415[0] = fRec415[1] + fConst18 * fTemp685;
			float fTemp686 = fRec415[1] + fConst17 * fTemp685;
			fRec416[0] = fRec416[1] + fConst35 * fTemp686;
			float fTemp687 = fConst15 * fTemp684 + fTemp682 + 1.3335215f * (fRec416[1] + fConst14 * fTemp686) - (fRec216[1] + fRec214[1]);
			fRec214[0] = fRec214[1] + fConst13 * fTemp687;
			float fTemp688 = fRec214[1] + fConst12 * fTemp687 - (fConst8 * fRec212[1] + fRec213[1]);
			fRec212[0] = fRec212[1] + fConst10 * fTemp688;
			float fTemp689 = fRec212[1] + fConst9 * fTemp688;
			fRec213[0] = fRec213[1] + fConst36 * fTemp689;
			float fTemp690 = fConst11 * fTemp687;
			float fTemp691 = fTemp690 - (fConst8 * fRec417[1] + fRec418[1]);
			fRec417[0] = fRec417[1] + fConst10 * fTemp691;
			float fTemp692 = fRec417[1] + fConst9 * fTemp691;
			fRec418[0] = fRec418[1] + fConst36 * fTemp692;
			float fTemp693 = ((iSlow3) ? fTemp680 : fConst7 * fTemp689 + 1.2589254f * (fTemp690 - (fRec418[1] + fConst7 * fTemp692 + fTemp692)) + fRec213[1]);
			float fTemp694 = ((iSlow2) ? 0.0f : fTemp693) - fConst38 * (fConst38 * (fConst39 * fRec419[1] + fRec420[1]) + fConst5 * fRec419[1]);
			float fTemp695 = fRec419[1] + fConst40 * fTemp694;
			fRec419[0] = 2.0f * fTemp695 - fRec419[1];
			float fTemp696 = fRec420[1] + fConst39 * fTemp695;
			fRec420[0] = 2.0f * fTemp696 - fRec420[1];
			float fTemp697 = ((iSlow2) ? fTemp693 : fConst6 * fTemp694 + fConst38 * (fConst38 * fTemp696 + fConst41 * fTemp695));
			float fTemp698 = fTemp697 - fRec421[1];
			fRec421[0] = fRec421[1] + fConst44 * fTemp698;
			float fTemp699 = std::fabs(fRec421[1] + fConst43 * fTemp698);
			fVec1[0] = fTemp699;
			fRec422[0] = fConst45 * (fRec422[1] + std::min<float>(3.4028235e+38f, fVec1[1] - fTemp699));
			float fTemp700 = fTemp697 * (1.0f + fSlow809 * std::max<float>(0.0f, 0.18f - (fTemp699 + fRec422[0])));
			float fTemp701 = ((iSlow1) ? 0.0f : fTemp700);
			float fTemp702 = std::fabs(std::fabs(fTemp352) + std::fabs(fTemp701));
			float fTemp703 = ((fTemp702 > fRec211[1]) ? fConst47 : fConst46);
			fRec211[0] = fTemp702 * (1.0f - fTemp703) + fRec211[1] * fTemp703;
			float fTemp704 = fSlow810 * std::max<float>(2e+01f * std::log10(std::max<float>(1.1754944e-38f, fRec211[0])) - fSlow811, 0.0f);
			fVec2[0] = fTemp704;
			fRec423[0] = fConst48 * (fRec423[1] + std::min<float>(3.4028235e+38f, fVec2[1] - fTemp704));
			float fTemp705 = std::pow(1e+01f, 0.05f * (fTemp704 + fRec423[0]));
			float fTemp706 = ((iSlow1) ? fTemp351 : fTemp352 * fTemp705);
			float fTemp707 = ((iSlow0) ? 0.0f : fTemp706);
			fVec3[IOTA0 & 1023] = fTemp707;
			float fTemp708 = ((iSlow1) ? fTemp700 : fTemp701 * fTemp705);
			float fTemp709 = ((iSlow0) ? 0.0f : fTemp708);
			fVec4[IOTA0 & 1023] = fTemp709;
			float fTemp710 = std::fabs(std::max<float>(std::fabs(fTemp707), std::fabs(fTemp709)));
			int iTemp711 = (fTemp710 >= fRec426[1]) | (static_cast<float>(iRec425[1]) >= fConst49);
			iRec425[0] = ((iTemp711) ? 0 : faust_wrap_add(1, iRec425[1]));
			fRec426[0] = ((iTemp711) ? fTemp710 : fRec426[1]);
			fRec427[0] = fConst51 * (fRec427[1] + std::min<float>(3.4028235e+38f, fRec426[1] - fRec426[0]));
			float fTemp712 = std::fabs(fRec426[0] + fRec427[0]);
			fRec424[0] = std::max<float>(fTemp712, fConst52 * fRec424[1] + fConst53 * fTemp712);
			float fTemp713 = std::min<float>(1.0f, 0.8912509f / std::max<float>(fRec424[0], 1.1920929e-07f));
			output0[i0] = static_cast<FAUSTFLOAT>(std::min<float>(0.8912509f, std::max<float>(-0.8912509f, ((iSlow0) ? fTemp706 : fVec3[(faust_wrap_sub(IOTA0, iConst50)) & 1023] * fTemp713))));
			output1[i0] = static_cast<FAUSTFLOAT>(std::min<float>(0.8912509f, std::max<float>(-0.8912509f, ((iSlow0) ? fTemp708 : fTemp713 * fVec4[(faust_wrap_sub(IOTA0, iConst50)) & 1023]))));
			fRec7[1] = fRec7[0];
			fRec8[1] = fRec8[0];
			fRec9[1] = fRec9[0];
			fRec10[1] = fRec10[0];
			fRec11[1] = fRec11[0];
			fRec12[1] = fRec12[0];
			fRec13[1] = fRec13[0];
			fRec14[1] = fRec14[0];
			fRec15[1] = fRec15[0];
			fRec16[1] = fRec16[0];
			fRec17[1] = fRec17[0];
			fRec18[1] = fRec18[0];
			fRec19[1] = fRec19[0];
			fRec20[1] = fRec20[0];
			fRec21[1] = fRec21[0];
			fRec22[1] = fRec22[0];
			fRec23[1] = fRec23[0];
			fRec24[1] = fRec24[0];
			fRec25[1] = fRec25[0];
			fRec26[1] = fRec26[0];
			fRec27[1] = fRec27[0];
			fRec28[1] = fRec28[0];
			fRec29[1] = fRec29[0];
			fRec30[1] = fRec30[0];
			fRec31[1] = fRec31[0];
			fRec32[1] = fRec32[0];
			fRec33[1] = fRec33[0];
			fRec34[1] = fRec34[0];
			fRec35[1] = fRec35[0];
			fRec36[1] = fRec36[0];
			fRec37[1] = fRec37[0];
			fRec38[1] = fRec38[0];
			fRec39[1] = fRec39[0];
			fRec40[1] = fRec40[0];
			fRec41[1] = fRec41[0];
			fRec42[1] = fRec42[0];
			fRec43[1] = fRec43[0];
			fRec44[1] = fRec44[0];
			fRec45[1] = fRec45[0];
			fRec46[1] = fRec46[0];
			fRec47[1] = fRec47[0];
			fRec48[1] = fRec48[0];
			fRec49[1] = fRec49[0];
			fRec50[1] = fRec50[0];
			fRec51[1] = fRec51[0];
			fRec52[1] = fRec52[0];
			fRec53[1] = fRec53[0];
			fRec54[1] = fRec54[0];
			fRec55[1] = fRec55[0];
			fRec56[1] = fRec56[0];
			fRec57[1] = fRec57[0];
			fRec58[1] = fRec58[0];
			fRec59[1] = fRec59[0];
			fRec60[1] = fRec60[0];
			fRec61[1] = fRec61[0];
			fRec62[1] = fRec62[0];
			fRec63[1] = fRec63[0];
			fRec64[1] = fRec64[0];
			fRec65[1] = fRec65[0];
			fRec66[1] = fRec66[0];
			fRec67[1] = fRec67[0];
			fRec68[1] = fRec68[0];
			fRec69[1] = fRec69[0];
			fRec70[1] = fRec70[0];
			fRec71[1] = fRec71[0];
			fRec72[1] = fRec72[0];
			fRec73[1] = fRec73[0];
			fRec74[1] = fRec74[0];
			fRec75[1] = fRec75[0];
			fRec76[1] = fRec76[0];
			fRec77[1] = fRec77[0];
			fRec78[1] = fRec78[0];
			fRec79[1] = fRec79[0];
			fRec80[1] = fRec80[0];
			fRec81[1] = fRec81[0];
			fRec82[1] = fRec82[0];
			fRec83[1] = fRec83[0];
			fRec84[1] = fRec84[0];
			fRec85[1] = fRec85[0];
			fRec86[1] = fRec86[0];
			fRec87[1] = fRec87[0];
			fRec88[1] = fRec88[0];
			fRec89[1] = fRec89[0];
			fRec90[1] = fRec90[0];
			fRec91[1] = fRec91[0];
			fRec92[1] = fRec92[0];
			fRec93[1] = fRec93[0];
			fRec94[1] = fRec94[0];
			fRec95[1] = fRec95[0];
			fRec96[1] = fRec96[0];
			fRec97[1] = fRec97[0];
			fRec98[1] = fRec98[0];
			fRec99[1] = fRec99[0];
			fRec100[1] = fRec100[0];
			fRec101[1] = fRec101[0];
			fRec102[1] = fRec102[0];
			fRec103[1] = fRec103[0];
			fRec104[1] = fRec104[0];
			fRec105[1] = fRec105[0];
			fRec106[1] = fRec106[0];
			fRec107[1] = fRec107[0];
			fRec108[1] = fRec108[0];
			fRec109[1] = fRec109[0];
			fRec110[1] = fRec110[0];
			fRec111[1] = fRec111[0];
			fRec112[1] = fRec112[0];
			fRec113[1] = fRec113[0];
			fRec114[1] = fRec114[0];
			fRec115[1] = fRec115[0];
			fRec116[1] = fRec116[0];
			fRec117[1] = fRec117[0];
			fRec118[1] = fRec118[0];
			fRec119[1] = fRec119[0];
			fRec120[1] = fRec120[0];
			fRec121[1] = fRec121[0];
			fRec122[1] = fRec122[0];
			fRec123[1] = fRec123[0];
			fRec124[1] = fRec124[0];
			fRec125[1] = fRec125[0];
			fRec126[1] = fRec126[0];
			fRec127[1] = fRec127[0];
			fRec128[1] = fRec128[0];
			fRec129[1] = fRec129[0];
			fRec130[1] = fRec130[0];
			fRec131[1] = fRec131[0];
			fRec132[1] = fRec132[0];
			fRec133[1] = fRec133[0];
			fRec134[1] = fRec134[0];
			fRec135[1] = fRec135[0];
			fRec136[1] = fRec136[0];
			fRec137[1] = fRec137[0];
			fRec138[1] = fRec138[0];
			fRec139[1] = fRec139[0];
			fRec140[1] = fRec140[0];
			fRec141[1] = fRec141[0];
			fRec142[1] = fRec142[0];
			fRec143[1] = fRec143[0];
			fRec144[1] = fRec144[0];
			fRec145[1] = fRec145[0];
			fRec146[1] = fRec146[0];
			fRec147[1] = fRec147[0];
			fRec148[1] = fRec148[0];
			fRec149[1] = fRec149[0];
			fRec150[1] = fRec150[0];
			fRec151[1] = fRec151[0];
			fRec152[1] = fRec152[0];
			fRec153[1] = fRec153[0];
			fRec154[1] = fRec154[0];
			fRec155[1] = fRec155[0];
			fRec156[1] = fRec156[0];
			fRec157[1] = fRec157[0];
			fRec158[1] = fRec158[0];
			fRec159[1] = fRec159[0];
			fRec160[1] = fRec160[0];
			fRec161[1] = fRec161[0];
			fRec162[1] = fRec162[0];
			fRec163[1] = fRec163[0];
			fRec164[1] = fRec164[0];
			fRec165[1] = fRec165[0];
			fRec166[1] = fRec166[0];
			fRec167[1] = fRec167[0];
			fRec168[1] = fRec168[0];
			fRec169[1] = fRec169[0];
			fRec170[1] = fRec170[0];
			fRec171[1] = fRec171[0];
			fRec172[1] = fRec172[0];
			fRec173[1] = fRec173[0];
			fRec174[1] = fRec174[0];
			fRec175[1] = fRec175[0];
			fRec176[1] = fRec176[0];
			fRec177[1] = fRec177[0];
			fRec178[1] = fRec178[0];
			fRec179[1] = fRec179[0];
			fRec180[1] = fRec180[0];
			fRec181[1] = fRec181[0];
			fRec182[1] = fRec182[0];
			fRec183[1] = fRec183[0];
			fRec184[1] = fRec184[0];
			fRec185[1] = fRec185[0];
			fRec186[1] = fRec186[0];
			fRec187[1] = fRec187[0];
			fRec188[1] = fRec188[0];
			fRec189[1] = fRec189[0];
			fRec190[1] = fRec190[0];
			fRec191[1] = fRec191[0];
			fRec192[1] = fRec192[0];
			fRec193[1] = fRec193[0];
			fRec194[1] = fRec194[0];
			fRec195[1] = fRec195[0];
			fRec196[1] = fRec196[0];
			fRec197[1] = fRec197[0];
			fRec198[1] = fRec198[0];
			fRec199[1] = fRec199[0];
			fRec5[1] = fRec5[0];
			fRec6[1] = fRec6[0];
			fRec200[1] = fRec200[0];
			fRec201[1] = fRec201[0];
			fRec202[1] = fRec202[0];
			fRec3[1] = fRec3[0];
			fRec4[1] = fRec4[0];
			fRec203[1] = fRec203[0];
			fRec204[1] = fRec204[0];
			fRec2[1] = fRec2[0];
			fRec0[1] = fRec0[0];
			fRec1[1] = fRec1[0];
			fRec205[1] = fRec205[0];
			fRec206[1] = fRec206[0];
			fRec207[1] = fRec207[0];
			fRec208[1] = fRec208[0];
			fRec209[1] = fRec209[0];
			fVec0[1] = fVec0[0];
			fRec210[1] = fRec210[0];
			fRec219[1] = fRec219[0];
			fRec220[1] = fRec220[0];
			fRec221[1] = fRec221[0];
			fRec222[1] = fRec222[0];
			fRec223[1] = fRec223[0];
			fRec224[1] = fRec224[0];
			fRec225[1] = fRec225[0];
			fRec226[1] = fRec226[0];
			fRec227[1] = fRec227[0];
			fRec228[1] = fRec228[0];
			fRec229[1] = fRec229[0];
			fRec230[1] = fRec230[0];
			fRec231[1] = fRec231[0];
			fRec232[1] = fRec232[0];
			fRec233[1] = fRec233[0];
			fRec234[1] = fRec234[0];
			fRec235[1] = fRec235[0];
			fRec236[1] = fRec236[0];
			fRec237[1] = fRec237[0];
			fRec238[1] = fRec238[0];
			fRec239[1] = fRec239[0];
			fRec240[1] = fRec240[0];
			fRec241[1] = fRec241[0];
			fRec242[1] = fRec242[0];
			fRec243[1] = fRec243[0];
			fRec244[1] = fRec244[0];
			fRec245[1] = fRec245[0];
			fRec246[1] = fRec246[0];
			fRec247[1] = fRec247[0];
			fRec248[1] = fRec248[0];
			fRec249[1] = fRec249[0];
			fRec250[1] = fRec250[0];
			fRec251[1] = fRec251[0];
			fRec252[1] = fRec252[0];
			fRec253[1] = fRec253[0];
			fRec254[1] = fRec254[0];
			fRec255[1] = fRec255[0];
			fRec256[1] = fRec256[0];
			fRec257[1] = fRec257[0];
			fRec258[1] = fRec258[0];
			fRec259[1] = fRec259[0];
			fRec260[1] = fRec260[0];
			fRec261[1] = fRec261[0];
			fRec262[1] = fRec262[0];
			fRec263[1] = fRec263[0];
			fRec264[1] = fRec264[0];
			fRec265[1] = fRec265[0];
			fRec266[1] = fRec266[0];
			fRec267[1] = fRec267[0];
			fRec268[1] = fRec268[0];
			fRec269[1] = fRec269[0];
			fRec270[1] = fRec270[0];
			fRec271[1] = fRec271[0];
			fRec272[1] = fRec272[0];
			fRec273[1] = fRec273[0];
			fRec274[1] = fRec274[0];
			fRec275[1] = fRec275[0];
			fRec276[1] = fRec276[0];
			fRec277[1] = fRec277[0];
			fRec278[1] = fRec278[0];
			fRec279[1] = fRec279[0];
			fRec280[1] = fRec280[0];
			fRec281[1] = fRec281[0];
			fRec282[1] = fRec282[0];
			fRec283[1] = fRec283[0];
			fRec284[1] = fRec284[0];
			fRec285[1] = fRec285[0];
			fRec286[1] = fRec286[0];
			fRec287[1] = fRec287[0];
			fRec288[1] = fRec288[0];
			fRec289[1] = fRec289[0];
			fRec290[1] = fRec290[0];
			fRec291[1] = fRec291[0];
			fRec292[1] = fRec292[0];
			fRec293[1] = fRec293[0];
			fRec294[1] = fRec294[0];
			fRec295[1] = fRec295[0];
			fRec296[1] = fRec296[0];
			fRec297[1] = fRec297[0];
			fRec298[1] = fRec298[0];
			fRec299[1] = fRec299[0];
			fRec300[1] = fRec300[0];
			fRec301[1] = fRec301[0];
			fRec302[1] = fRec302[0];
			fRec303[1] = fRec303[0];
			fRec304[1] = fRec304[0];
			fRec305[1] = fRec305[0];
			fRec306[1] = fRec306[0];
			fRec307[1] = fRec307[0];
			fRec308[1] = fRec308[0];
			fRec309[1] = fRec309[0];
			fRec310[1] = fRec310[0];
			fRec311[1] = fRec311[0];
			fRec312[1] = fRec312[0];
			fRec313[1] = fRec313[0];
			fRec314[1] = fRec314[0];
			fRec315[1] = fRec315[0];
			fRec316[1] = fRec316[0];
			fRec317[1] = fRec317[0];
			fRec318[1] = fRec318[0];
			fRec319[1] = fRec319[0];
			fRec320[1] = fRec320[0];
			fRec321[1] = fRec321[0];
			fRec322[1] = fRec322[0];
			fRec323[1] = fRec323[0];
			fRec324[1] = fRec324[0];
			fRec325[1] = fRec325[0];
			fRec326[1] = fRec326[0];
			fRec327[1] = fRec327[0];
			fRec328[1] = fRec328[0];
			fRec329[1] = fRec329[0];
			fRec330[1] = fRec330[0];
			fRec331[1] = fRec331[0];
			fRec332[1] = fRec332[0];
			fRec333[1] = fRec333[0];
			fRec334[1] = fRec334[0];
			fRec335[1] = fRec335[0];
			fRec336[1] = fRec336[0];
			fRec337[1] = fRec337[0];
			fRec338[1] = fRec338[0];
			fRec339[1] = fRec339[0];
			fRec340[1] = fRec340[0];
			fRec341[1] = fRec341[0];
			fRec342[1] = fRec342[0];
			fRec343[1] = fRec343[0];
			fRec344[1] = fRec344[0];
			fRec345[1] = fRec345[0];
			fRec346[1] = fRec346[0];
			fRec347[1] = fRec347[0];
			fRec348[1] = fRec348[0];
			fRec349[1] = fRec349[0];
			fRec350[1] = fRec350[0];
			fRec351[1] = fRec351[0];
			fRec352[1] = fRec352[0];
			fRec353[1] = fRec353[0];
			fRec354[1] = fRec354[0];
			fRec355[1] = fRec355[0];
			fRec356[1] = fRec356[0];
			fRec357[1] = fRec357[0];
			fRec358[1] = fRec358[0];
			fRec359[1] = fRec359[0];
			fRec360[1] = fRec360[0];
			fRec361[1] = fRec361[0];
			fRec362[1] = fRec362[0];
			fRec363[1] = fRec363[0];
			fRec364[1] = fRec364[0];
			fRec365[1] = fRec365[0];
			fRec366[1] = fRec366[0];
			fRec367[1] = fRec367[0];
			fRec368[1] = fRec368[0];
			fRec369[1] = fRec369[0];
			fRec370[1] = fRec370[0];
			fRec371[1] = fRec371[0];
			fRec372[1] = fRec372[0];
			fRec373[1] = fRec373[0];
			fRec374[1] = fRec374[0];
			fRec375[1] = fRec375[0];
			fRec376[1] = fRec376[0];
			fRec377[1] = fRec377[0];
			fRec378[1] = fRec378[0];
			fRec379[1] = fRec379[0];
			fRec380[1] = fRec380[0];
			fRec381[1] = fRec381[0];
			fRec382[1] = fRec382[0];
			fRec383[1] = fRec383[0];
			fRec384[1] = fRec384[0];
			fRec385[1] = fRec385[0];
			fRec386[1] = fRec386[0];
			fRec387[1] = fRec387[0];
			fRec388[1] = fRec388[0];
			fRec389[1] = fRec389[0];
			fRec390[1] = fRec390[0];
			fRec391[1] = fRec391[0];
			fRec392[1] = fRec392[0];
			fRec393[1] = fRec393[0];
			fRec394[1] = fRec394[0];
			fRec395[1] = fRec395[0];
			fRec396[1] = fRec396[0];
			fRec397[1] = fRec397[0];
			fRec398[1] = fRec398[0];
			fRec399[1] = fRec399[0];
			fRec400[1] = fRec400[0];
			fRec401[1] = fRec401[0];
			fRec402[1] = fRec402[0];
			fRec403[1] = fRec403[0];
			fRec404[1] = fRec404[0];
			fRec405[1] = fRec405[0];
			fRec406[1] = fRec406[0];
			fRec407[1] = fRec407[0];
			fRec408[1] = fRec408[0];
			fRec409[1] = fRec409[0];
			fRec410[1] = fRec410[0];
			fRec411[1] = fRec411[0];
			fRec217[1] = fRec217[0];
			fRec218[1] = fRec218[0];
			fRec412[1] = fRec412[0];
			fRec413[1] = fRec413[0];
			fRec414[1] = fRec414[0];
			fRec215[1] = fRec215[0];
			fRec216[1] = fRec216[0];
			fRec415[1] = fRec415[0];
			fRec416[1] = fRec416[0];
			fRec214[1] = fRec214[0];
			fRec212[1] = fRec212[0];
			fRec213[1] = fRec213[0];
			fRec417[1] = fRec417[0];
			fRec418[1] = fRec418[0];
			fRec419[1] = fRec419[0];
			fRec420[1] = fRec420[0];
			fRec421[1] = fRec421[0];
			fVec1[1] = fVec1[0];
			fRec422[1] = fRec422[0];
			fRec211[1] = fRec211[0];
			fVec2[1] = fVec2[0];
			fRec423[1] = fRec423[0];
			IOTA0 = faust_wrap_add(IOTA0, 1);
			iRec425[1] = iRec425[0];
			fRec426[1] = fRec426[0];
			fRec427[1] = fRec427[0];
			fRec424[1] = fRec424[0];
		}
	}

};

#endif
