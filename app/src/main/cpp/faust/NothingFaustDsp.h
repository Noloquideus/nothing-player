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
	FAUSTFLOAT fCheckbox20;
	FAUSTFLOAT fEntry16;
	FAUSTFLOAT fHslider49;
	FAUSTFLOAT fHslider50;
	FAUSTFLOAT fHslider51;
	FAUSTFLOAT fCheckbox21;
	FAUSTFLOAT fEntry17;
	FAUSTFLOAT fHslider52;
	FAUSTFLOAT fHslider53;
	FAUSTFLOAT fHslider54;
	FAUSTFLOAT fCheckbox22;
	FAUSTFLOAT fEntry18;
	FAUSTFLOAT fHslider55;
	FAUSTFLOAT fHslider56;
	FAUSTFLOAT fHslider57;
	FAUSTFLOAT fCheckbox23;
	FAUSTFLOAT fEntry19;
	FAUSTFLOAT fHslider58;
	FAUSTFLOAT fHslider59;
	FAUSTFLOAT fHslider60;
	FAUSTFLOAT fCheckbox24;
	FAUSTFLOAT fEntry20;
	FAUSTFLOAT fHslider61;
	FAUSTFLOAT fHslider62;
	FAUSTFLOAT fHslider63;
	FAUSTFLOAT fCheckbox25;
	FAUSTFLOAT fEntry21;
	FAUSTFLOAT fHslider64;
	FAUSTFLOAT fHslider65;
	FAUSTFLOAT fHslider66;
	FAUSTFLOAT fCheckbox26;
	FAUSTFLOAT fEntry22;
	FAUSTFLOAT fHslider67;
	FAUSTFLOAT fHslider68;
	FAUSTFLOAT fHslider69;
	FAUSTFLOAT fCheckbox27;
	FAUSTFLOAT fEntry23;
	FAUSTFLOAT fHslider70;
	FAUSTFLOAT fHslider71;
	FAUSTFLOAT fHslider72;
	FAUSTFLOAT fCheckbox28;
	FAUSTFLOAT fEntry24;
	FAUSTFLOAT fHslider73;
	FAUSTFLOAT fHslider74;
	FAUSTFLOAT fHslider75;
	FAUSTFLOAT fCheckbox29;
	FAUSTFLOAT fEntry25;
	FAUSTFLOAT fHslider76;
	FAUSTFLOAT fHslider77;
	FAUSTFLOAT fHslider78;
	FAUSTFLOAT fCheckbox30;
	FAUSTFLOAT fEntry26;
	FAUSTFLOAT fHslider79;
	FAUSTFLOAT fHslider80;
	FAUSTFLOAT fHslider81;
	FAUSTFLOAT fCheckbox31;
	FAUSTFLOAT fEntry27;
	FAUSTFLOAT fHslider82;
	FAUSTFLOAT fHslider83;
	FAUSTFLOAT fHslider84;
	FAUSTFLOAT fCheckbox32;
	FAUSTFLOAT fEntry28;
	FAUSTFLOAT fHslider85;
	FAUSTFLOAT fHslider86;
	FAUSTFLOAT fHslider87;
	FAUSTFLOAT fCheckbox33;
	FAUSTFLOAT fEntry29;
	FAUSTFLOAT fHslider88;
	FAUSTFLOAT fHslider89;
	FAUSTFLOAT fHslider90;
	FAUSTFLOAT fCheckbox34;
	FAUSTFLOAT fEntry30;
	FAUSTFLOAT fHslider91;
	FAUSTFLOAT fHslider92;
	FAUSTFLOAT fHslider93;
	FAUSTFLOAT fCheckbox35;
	FAUSTFLOAT fEntry31;
	FAUSTFLOAT fHslider94;
	FAUSTFLOAT fHslider95;
	FAUSTFLOAT fHslider96;
	FAUSTFLOAT fHslider97;
	FAUSTFLOAT fHslider98;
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
	float fRec199[2];
	float fRec200[2];
	float fRec201[2];
	float fRec202[2];
	float fRec203[2];
	float fRec204[2];
	float fRec205[2];
	float fRec206[2];
	float fRec207[2];
	float fRec208[2];
	float fRec209[2];
	float fRec210[2];
	float fRec211[2];
	float fRec212[2];
	float fRec213[2];
	float fRec214[2];
	float fRec215[2];
	float fRec216[2];
	float fRec217[2];
	float fRec218[2];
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
	float fConst29;
	float fConst30;
	float fRec327[2];
	float fRec5[2];
	float fConst31;
	float fRec6[2];
	float fRec328[2];
	float fRec329[2];
	float fConst32;
	float fConst33;
	float fRec330[2];
	float fRec3[2];
	float fConst34;
	float fRec4[2];
	float fRec331[2];
	float fRec332[2];
	float fRec2[2];
	float fRec0[2];
	float fConst35;
	float fRec1[2];
	float fRec333[2];
	float fRec334[2];
	float fConst36;
	float fConst37;
	float fConst38;
	float fConst39;
	float fRec335[2];
	float fRec336[2];
	float fConst40;
	FAUSTFLOAT fCheckbox36;
	float fConst41;
	float fConst42;
	float fConst43;
	float fRec337[2];
	float fVec0[2];
	float fConst44;
	float fRec338[2];
	FAUSTFLOAT fHslider99;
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
	float fRec412[2];
	float fRec413[2];
	float fRec414[2];
	float fRec415[2];
	float fRec416[2];
	float fRec417[2];
	float fRec418[2];
	float fRec419[2];
	float fRec420[2];
	float fRec421[2];
	float fRec422[2];
	float fRec423[2];
	float fRec424[2];
	float fRec425[2];
	float fRec426[2];
	float fRec427[2];
	float fRec428[2];
	float fRec429[2];
	float fRec430[2];
	float fRec431[2];
	float fRec432[2];
	float fRec433[2];
	float fRec434[2];
	float fRec435[2];
	float fRec436[2];
	float fRec437[2];
	float fRec438[2];
	float fRec439[2];
	float fRec440[2];
	float fRec441[2];
	float fRec442[2];
	float fRec443[2];
	float fRec444[2];
	float fRec445[2];
	float fRec446[2];
	float fRec447[2];
	float fRec448[2];
	float fRec449[2];
	float fRec450[2];
	float fRec451[2];
	float fRec452[2];
	float fRec453[2];
	float fRec454[2];
	float fRec455[2];
	float fRec456[2];
	float fRec457[2];
	float fRec458[2];
	float fRec459[2];
	float fRec460[2];
	float fRec461[2];
	float fRec462[2];
	float fRec463[2];
	float fRec464[2];
	float fRec465[2];
	float fRec466[2];
	float fRec467[2];
	float fRec468[2];
	float fRec469[2];
	float fRec470[2];
	float fRec471[2];
	float fRec472[2];
	float fRec473[2];
	float fRec474[2];
	float fRec475[2];
	float fRec476[2];
	float fRec477[2];
	float fRec478[2];
	float fRec479[2];
	float fRec480[2];
	float fRec481[2];
	float fRec482[2];
	float fRec483[2];
	float fRec484[2];
	float fRec485[2];
	float fRec486[2];
	float fRec487[2];
	float fRec488[2];
	float fRec489[2];
	float fRec490[2];
	float fRec491[2];
	float fRec492[2];
	float fRec493[2];
	float fRec494[2];
	float fRec495[2];
	float fRec496[2];
	float fRec497[2];
	float fRec498[2];
	float fRec499[2];
	float fRec500[2];
	float fRec501[2];
	float fRec502[2];
	float fRec503[2];
	float fRec504[2];
	float fRec505[2];
	float fRec506[2];
	float fRec507[2];
	float fRec508[2];
	float fRec509[2];
	float fRec510[2];
	float fRec511[2];
	float fRec512[2];
	float fRec513[2];
	float fRec514[2];
	float fRec515[2];
	float fRec516[2];
	float fRec517[2];
	float fRec518[2];
	float fRec519[2];
	float fRec520[2];
	float fRec521[2];
	float fRec522[2];
	float fRec523[2];
	float fRec524[2];
	float fRec525[2];
	float fRec526[2];
	float fRec527[2];
	float fRec528[2];
	float fRec529[2];
	float fRec530[2];
	float fRec531[2];
	float fRec532[2];
	float fRec533[2];
	float fRec534[2];
	float fRec535[2];
	float fRec536[2];
	float fRec537[2];
	float fRec538[2];
	float fRec539[2];
	float fRec540[2];
	float fRec541[2];
	float fRec542[2];
	float fRec543[2];
	float fRec544[2];
	float fRec545[2];
	float fRec546[2];
	float fRec547[2];
	float fRec548[2];
	float fRec549[2];
	float fRec550[2];
	float fRec551[2];
	float fRec552[2];
	float fRec553[2];
	float fRec554[2];
	float fRec555[2];
	float fRec556[2];
	float fRec557[2];
	float fRec558[2];
	float fRec559[2];
	float fRec560[2];
	float fRec561[2];
	float fRec562[2];
	float fRec563[2];
	float fRec564[2];
	float fRec565[2];
	float fRec566[2];
	float fRec567[2];
	float fRec568[2];
	float fRec569[2];
	float fRec570[2];
	float fRec571[2];
	float fRec572[2];
	float fRec573[2];
	float fRec574[2];
	float fRec575[2];
	float fRec576[2];
	float fRec577[2];
	float fRec578[2];
	float fRec579[2];
	float fRec580[2];
	float fRec581[2];
	float fRec582[2];
	float fRec583[2];
	float fRec584[2];
	float fRec585[2];
	float fRec586[2];
	float fRec587[2];
	float fRec588[2];
	float fRec589[2];
	float fRec590[2];
	float fRec591[2];
	float fRec592[2];
	float fRec593[2];
	float fRec594[2];
	float fRec595[2];
	float fRec596[2];
	float fRec597[2];
	float fRec598[2];
	float fRec599[2];
	float fRec600[2];
	float fRec601[2];
	float fRec602[2];
	float fRec603[2];
	float fRec604[2];
	float fRec605[2];
	float fRec606[2];
	float fRec607[2];
	float fRec608[2];
	float fRec609[2];
	float fRec610[2];
	float fRec611[2];
	float fRec612[2];
	float fRec613[2];
	float fRec614[2];
	float fRec615[2];
	float fRec616[2];
	float fRec617[2];
	float fRec618[2];
	float fRec619[2];
	float fRec620[2];
	float fRec621[2];
	float fRec622[2];
	float fRec623[2];
	float fRec624[2];
	float fRec625[2];
	float fRec626[2];
	float fRec627[2];
	float fRec628[2];
	float fRec629[2];
	float fRec630[2];
	float fRec631[2];
	float fRec632[2];
	float fRec633[2];
	float fRec634[2];
	float fRec635[2];
	float fRec636[2];
	float fRec637[2];
	float fRec638[2];
	float fRec639[2];
	float fRec640[2];
	float fRec641[2];
	float fRec642[2];
	float fRec643[2];
	float fRec644[2];
	float fRec645[2];
	float fRec646[2];
	float fRec647[2];
	float fRec648[2];
	float fRec649[2];
	float fRec650[2];
	float fRec651[2];
	float fRec652[2];
	float fRec653[2];
	float fRec654[2];
	float fRec655[2];
	float fRec656[2];
	float fRec657[2];
	float fRec658[2];
	float fRec659[2];
	float fRec660[2];
	float fRec661[2];
	float fRec662[2];
	float fRec663[2];
	float fRec664[2];
	float fRec665[2];
	float fRec666[2];
	float fRec667[2];
	float fRec345[2];
	float fRec346[2];
	float fRec668[2];
	float fRec669[2];
	float fRec670[2];
	float fRec343[2];
	float fRec344[2];
	float fRec671[2];
	float fRec672[2];
	float fRec342[2];
	float fRec340[2];
	float fRec341[2];
	float fRec673[2];
	float fRec674[2];
	float fRec675[2];
	float fRec676[2];
	float fRec677[2];
	float fVec1[2];
	float fRec678[2];
	float fConst45;
	float fConst46;
	float fRec339[2];
	FAUSTFLOAT fHslider100;
	float fVec2[2];
	float fConst47;
	float fRec679[2];
	int IOTA0;
	float fVec3[1024];
	float fConst48;
	int iConst49;
	float fVec4[1024];
	int iRec681[2];
	float fRec682[2];
	float fConst50;
	float fRec683[2];
	float fConst51;
	float fConst52;
	float fRec680[2];
	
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
		fConst29 = fConst20 * fConst25;
		fConst30 = 2.0f * fConst29;
		fConst31 = 2.0f * fConst20;
		fConst32 = fConst14 * fConst19;
		fConst33 = 2.0f * fConst32;
		fConst34 = 2.0f * fConst14;
		fConst35 = 2.0f * fConst7;
		fConst36 = std::max<float>(std::fabs(fConst5), 1.0f);
		fConst37 = 1.0f / fConst36;
		fConst38 = fConst36 * fConst3;
		fConst39 = fConst38 * fConst6;
		fConst40 = 29325.668f / fConst4;
		fConst41 = std::tan(std::max<float>(0.0f, std::min<float>(376.99112f / fConst0, 1.5676547f)));
		fConst42 = fConst41 * std::min<float>(3.4028235e+38f, 1.0f / (fConst41 + 1.0f));
		fConst43 = 2.0f * fConst42;
		fConst44 = std::exp(-(2e+01f / fConst0));
		fConst45 = std::exp(-(6.6666665f / fConst0));
		fConst46 = std::exp(-(5e+01f / fConst0));
		fConst47 = std::exp(-(1e+02f / fConst0));
		fConst48 = 0.004f * fConst0;
		iConst49 = static_cast<int>(fConst48);
		fConst50 = std::exp(-(1e+03f / fConst0));
		fConst51 = std::exp(-(1e+01f / fConst0));
		fConst52 = 1.0f - fConst51;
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
		fCheckbox20 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry16 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider49 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider50 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider51 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox21 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry17 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider52 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider53 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider54 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox22 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry18 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider55 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider56 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider57 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox23 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry19 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider58 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider59 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider60 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox24 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry20 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider61 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider62 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider63 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox25 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry21 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider64 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider65 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider66 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox26 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry22 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider67 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider68 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider69 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox27 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry23 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider70 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider71 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider72 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox28 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry24 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider73 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider74 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider75 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox29 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry25 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider76 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider77 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider78 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox30 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry26 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider79 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider80 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider81 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox31 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry27 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider82 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider83 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider84 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox32 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry28 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider85 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider86 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider87 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox33 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry29 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider88 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider89 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider90 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox34 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry30 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider91 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider92 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider93 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox35 = static_cast<FAUSTFLOAT>(0.0f);
		fEntry31 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider94 = static_cast<FAUSTFLOAT>(1e+03f);
		fHslider95 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider96 = static_cast<FAUSTFLOAT>(1.0f);
		fHslider97 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider98 = static_cast<FAUSTFLOAT>(1.0f);
		fCheckbox36 = static_cast<FAUSTFLOAT>(0.0f);
		fHslider99 = static_cast<FAUSTFLOAT>(2.0f);
		fHslider100 = static_cast<FAUSTFLOAT>(-18.0f);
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
			fRec200[l193] = 0.0f;
		}
		for (int l194 = 0; l194 < 2; l194 = faust_wrap_add(l194, 1)) {
			fRec201[l194] = 0.0f;
		}
		for (int l195 = 0; l195 < 2; l195 = faust_wrap_add(l195, 1)) {
			fRec202[l195] = 0.0f;
		}
		for (int l196 = 0; l196 < 2; l196 = faust_wrap_add(l196, 1)) {
			fRec203[l196] = 0.0f;
		}
		for (int l197 = 0; l197 < 2; l197 = faust_wrap_add(l197, 1)) {
			fRec204[l197] = 0.0f;
		}
		for (int l198 = 0; l198 < 2; l198 = faust_wrap_add(l198, 1)) {
			fRec205[l198] = 0.0f;
		}
		for (int l199 = 0; l199 < 2; l199 = faust_wrap_add(l199, 1)) {
			fRec206[l199] = 0.0f;
		}
		for (int l200 = 0; l200 < 2; l200 = faust_wrap_add(l200, 1)) {
			fRec207[l200] = 0.0f;
		}
		for (int l201 = 0; l201 < 2; l201 = faust_wrap_add(l201, 1)) {
			fRec208[l201] = 0.0f;
		}
		for (int l202 = 0; l202 < 2; l202 = faust_wrap_add(l202, 1)) {
			fRec209[l202] = 0.0f;
		}
		for (int l203 = 0; l203 < 2; l203 = faust_wrap_add(l203, 1)) {
			fRec210[l203] = 0.0f;
		}
		for (int l204 = 0; l204 < 2; l204 = faust_wrap_add(l204, 1)) {
			fRec211[l204] = 0.0f;
		}
		for (int l205 = 0; l205 < 2; l205 = faust_wrap_add(l205, 1)) {
			fRec212[l205] = 0.0f;
		}
		for (int l206 = 0; l206 < 2; l206 = faust_wrap_add(l206, 1)) {
			fRec213[l206] = 0.0f;
		}
		for (int l207 = 0; l207 < 2; l207 = faust_wrap_add(l207, 1)) {
			fRec214[l207] = 0.0f;
		}
		for (int l208 = 0; l208 < 2; l208 = faust_wrap_add(l208, 1)) {
			fRec215[l208] = 0.0f;
		}
		for (int l209 = 0; l209 < 2; l209 = faust_wrap_add(l209, 1)) {
			fRec216[l209] = 0.0f;
		}
		for (int l210 = 0; l210 < 2; l210 = faust_wrap_add(l210, 1)) {
			fRec217[l210] = 0.0f;
		}
		for (int l211 = 0; l211 < 2; l211 = faust_wrap_add(l211, 1)) {
			fRec218[l211] = 0.0f;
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
			fRec5[l321] = 0.0f;
		}
		for (int l322 = 0; l322 < 2; l322 = faust_wrap_add(l322, 1)) {
			fRec6[l322] = 0.0f;
		}
		for (int l323 = 0; l323 < 2; l323 = faust_wrap_add(l323, 1)) {
			fRec328[l323] = 0.0f;
		}
		for (int l324 = 0; l324 < 2; l324 = faust_wrap_add(l324, 1)) {
			fRec329[l324] = 0.0f;
		}
		for (int l325 = 0; l325 < 2; l325 = faust_wrap_add(l325, 1)) {
			fRec330[l325] = 0.0f;
		}
		for (int l326 = 0; l326 < 2; l326 = faust_wrap_add(l326, 1)) {
			fRec3[l326] = 0.0f;
		}
		for (int l327 = 0; l327 < 2; l327 = faust_wrap_add(l327, 1)) {
			fRec4[l327] = 0.0f;
		}
		for (int l328 = 0; l328 < 2; l328 = faust_wrap_add(l328, 1)) {
			fRec331[l328] = 0.0f;
		}
		for (int l329 = 0; l329 < 2; l329 = faust_wrap_add(l329, 1)) {
			fRec332[l329] = 0.0f;
		}
		for (int l330 = 0; l330 < 2; l330 = faust_wrap_add(l330, 1)) {
			fRec2[l330] = 0.0f;
		}
		for (int l331 = 0; l331 < 2; l331 = faust_wrap_add(l331, 1)) {
			fRec0[l331] = 0.0f;
		}
		for (int l332 = 0; l332 < 2; l332 = faust_wrap_add(l332, 1)) {
			fRec1[l332] = 0.0f;
		}
		for (int l333 = 0; l333 < 2; l333 = faust_wrap_add(l333, 1)) {
			fRec333[l333] = 0.0f;
		}
		for (int l334 = 0; l334 < 2; l334 = faust_wrap_add(l334, 1)) {
			fRec334[l334] = 0.0f;
		}
		for (int l335 = 0; l335 < 2; l335 = faust_wrap_add(l335, 1)) {
			fRec335[l335] = 0.0f;
		}
		for (int l336 = 0; l336 < 2; l336 = faust_wrap_add(l336, 1)) {
			fRec336[l336] = 0.0f;
		}
		for (int l337 = 0; l337 < 2; l337 = faust_wrap_add(l337, 1)) {
			fRec337[l337] = 0.0f;
		}
		for (int l338 = 0; l338 < 2; l338 = faust_wrap_add(l338, 1)) {
			fVec0[l338] = 0.0f;
		}
		for (int l339 = 0; l339 < 2; l339 = faust_wrap_add(l339, 1)) {
			fRec338[l339] = 0.0f;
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
			fRec412[l405] = 0.0f;
		}
		for (int l406 = 0; l406 < 2; l406 = faust_wrap_add(l406, 1)) {
			fRec413[l406] = 0.0f;
		}
		for (int l407 = 0; l407 < 2; l407 = faust_wrap_add(l407, 1)) {
			fRec414[l407] = 0.0f;
		}
		for (int l408 = 0; l408 < 2; l408 = faust_wrap_add(l408, 1)) {
			fRec415[l408] = 0.0f;
		}
		for (int l409 = 0; l409 < 2; l409 = faust_wrap_add(l409, 1)) {
			fRec416[l409] = 0.0f;
		}
		for (int l410 = 0; l410 < 2; l410 = faust_wrap_add(l410, 1)) {
			fRec417[l410] = 0.0f;
		}
		for (int l411 = 0; l411 < 2; l411 = faust_wrap_add(l411, 1)) {
			fRec418[l411] = 0.0f;
		}
		for (int l412 = 0; l412 < 2; l412 = faust_wrap_add(l412, 1)) {
			fRec419[l412] = 0.0f;
		}
		for (int l413 = 0; l413 < 2; l413 = faust_wrap_add(l413, 1)) {
			fRec420[l413] = 0.0f;
		}
		for (int l414 = 0; l414 < 2; l414 = faust_wrap_add(l414, 1)) {
			fRec421[l414] = 0.0f;
		}
		for (int l415 = 0; l415 < 2; l415 = faust_wrap_add(l415, 1)) {
			fRec422[l415] = 0.0f;
		}
		for (int l416 = 0; l416 < 2; l416 = faust_wrap_add(l416, 1)) {
			fRec423[l416] = 0.0f;
		}
		for (int l417 = 0; l417 < 2; l417 = faust_wrap_add(l417, 1)) {
			fRec424[l417] = 0.0f;
		}
		for (int l418 = 0; l418 < 2; l418 = faust_wrap_add(l418, 1)) {
			fRec425[l418] = 0.0f;
		}
		for (int l419 = 0; l419 < 2; l419 = faust_wrap_add(l419, 1)) {
			fRec426[l419] = 0.0f;
		}
		for (int l420 = 0; l420 < 2; l420 = faust_wrap_add(l420, 1)) {
			fRec427[l420] = 0.0f;
		}
		for (int l421 = 0; l421 < 2; l421 = faust_wrap_add(l421, 1)) {
			fRec428[l421] = 0.0f;
		}
		for (int l422 = 0; l422 < 2; l422 = faust_wrap_add(l422, 1)) {
			fRec429[l422] = 0.0f;
		}
		for (int l423 = 0; l423 < 2; l423 = faust_wrap_add(l423, 1)) {
			fRec430[l423] = 0.0f;
		}
		for (int l424 = 0; l424 < 2; l424 = faust_wrap_add(l424, 1)) {
			fRec431[l424] = 0.0f;
		}
		for (int l425 = 0; l425 < 2; l425 = faust_wrap_add(l425, 1)) {
			fRec432[l425] = 0.0f;
		}
		for (int l426 = 0; l426 < 2; l426 = faust_wrap_add(l426, 1)) {
			fRec433[l426] = 0.0f;
		}
		for (int l427 = 0; l427 < 2; l427 = faust_wrap_add(l427, 1)) {
			fRec434[l427] = 0.0f;
		}
		for (int l428 = 0; l428 < 2; l428 = faust_wrap_add(l428, 1)) {
			fRec435[l428] = 0.0f;
		}
		for (int l429 = 0; l429 < 2; l429 = faust_wrap_add(l429, 1)) {
			fRec436[l429] = 0.0f;
		}
		for (int l430 = 0; l430 < 2; l430 = faust_wrap_add(l430, 1)) {
			fRec437[l430] = 0.0f;
		}
		for (int l431 = 0; l431 < 2; l431 = faust_wrap_add(l431, 1)) {
			fRec438[l431] = 0.0f;
		}
		for (int l432 = 0; l432 < 2; l432 = faust_wrap_add(l432, 1)) {
			fRec439[l432] = 0.0f;
		}
		for (int l433 = 0; l433 < 2; l433 = faust_wrap_add(l433, 1)) {
			fRec440[l433] = 0.0f;
		}
		for (int l434 = 0; l434 < 2; l434 = faust_wrap_add(l434, 1)) {
			fRec441[l434] = 0.0f;
		}
		for (int l435 = 0; l435 < 2; l435 = faust_wrap_add(l435, 1)) {
			fRec442[l435] = 0.0f;
		}
		for (int l436 = 0; l436 < 2; l436 = faust_wrap_add(l436, 1)) {
			fRec443[l436] = 0.0f;
		}
		for (int l437 = 0; l437 < 2; l437 = faust_wrap_add(l437, 1)) {
			fRec444[l437] = 0.0f;
		}
		for (int l438 = 0; l438 < 2; l438 = faust_wrap_add(l438, 1)) {
			fRec445[l438] = 0.0f;
		}
		for (int l439 = 0; l439 < 2; l439 = faust_wrap_add(l439, 1)) {
			fRec446[l439] = 0.0f;
		}
		for (int l440 = 0; l440 < 2; l440 = faust_wrap_add(l440, 1)) {
			fRec447[l440] = 0.0f;
		}
		for (int l441 = 0; l441 < 2; l441 = faust_wrap_add(l441, 1)) {
			fRec448[l441] = 0.0f;
		}
		for (int l442 = 0; l442 < 2; l442 = faust_wrap_add(l442, 1)) {
			fRec449[l442] = 0.0f;
		}
		for (int l443 = 0; l443 < 2; l443 = faust_wrap_add(l443, 1)) {
			fRec450[l443] = 0.0f;
		}
		for (int l444 = 0; l444 < 2; l444 = faust_wrap_add(l444, 1)) {
			fRec451[l444] = 0.0f;
		}
		for (int l445 = 0; l445 < 2; l445 = faust_wrap_add(l445, 1)) {
			fRec452[l445] = 0.0f;
		}
		for (int l446 = 0; l446 < 2; l446 = faust_wrap_add(l446, 1)) {
			fRec453[l446] = 0.0f;
		}
		for (int l447 = 0; l447 < 2; l447 = faust_wrap_add(l447, 1)) {
			fRec454[l447] = 0.0f;
		}
		for (int l448 = 0; l448 < 2; l448 = faust_wrap_add(l448, 1)) {
			fRec455[l448] = 0.0f;
		}
		for (int l449 = 0; l449 < 2; l449 = faust_wrap_add(l449, 1)) {
			fRec456[l449] = 0.0f;
		}
		for (int l450 = 0; l450 < 2; l450 = faust_wrap_add(l450, 1)) {
			fRec457[l450] = 0.0f;
		}
		for (int l451 = 0; l451 < 2; l451 = faust_wrap_add(l451, 1)) {
			fRec458[l451] = 0.0f;
		}
		for (int l452 = 0; l452 < 2; l452 = faust_wrap_add(l452, 1)) {
			fRec459[l452] = 0.0f;
		}
		for (int l453 = 0; l453 < 2; l453 = faust_wrap_add(l453, 1)) {
			fRec460[l453] = 0.0f;
		}
		for (int l454 = 0; l454 < 2; l454 = faust_wrap_add(l454, 1)) {
			fRec461[l454] = 0.0f;
		}
		for (int l455 = 0; l455 < 2; l455 = faust_wrap_add(l455, 1)) {
			fRec462[l455] = 0.0f;
		}
		for (int l456 = 0; l456 < 2; l456 = faust_wrap_add(l456, 1)) {
			fRec463[l456] = 0.0f;
		}
		for (int l457 = 0; l457 < 2; l457 = faust_wrap_add(l457, 1)) {
			fRec464[l457] = 0.0f;
		}
		for (int l458 = 0; l458 < 2; l458 = faust_wrap_add(l458, 1)) {
			fRec465[l458] = 0.0f;
		}
		for (int l459 = 0; l459 < 2; l459 = faust_wrap_add(l459, 1)) {
			fRec466[l459] = 0.0f;
		}
		for (int l460 = 0; l460 < 2; l460 = faust_wrap_add(l460, 1)) {
			fRec467[l460] = 0.0f;
		}
		for (int l461 = 0; l461 < 2; l461 = faust_wrap_add(l461, 1)) {
			fRec468[l461] = 0.0f;
		}
		for (int l462 = 0; l462 < 2; l462 = faust_wrap_add(l462, 1)) {
			fRec469[l462] = 0.0f;
		}
		for (int l463 = 0; l463 < 2; l463 = faust_wrap_add(l463, 1)) {
			fRec470[l463] = 0.0f;
		}
		for (int l464 = 0; l464 < 2; l464 = faust_wrap_add(l464, 1)) {
			fRec471[l464] = 0.0f;
		}
		for (int l465 = 0; l465 < 2; l465 = faust_wrap_add(l465, 1)) {
			fRec472[l465] = 0.0f;
		}
		for (int l466 = 0; l466 < 2; l466 = faust_wrap_add(l466, 1)) {
			fRec473[l466] = 0.0f;
		}
		for (int l467 = 0; l467 < 2; l467 = faust_wrap_add(l467, 1)) {
			fRec474[l467] = 0.0f;
		}
		for (int l468 = 0; l468 < 2; l468 = faust_wrap_add(l468, 1)) {
			fRec475[l468] = 0.0f;
		}
		for (int l469 = 0; l469 < 2; l469 = faust_wrap_add(l469, 1)) {
			fRec476[l469] = 0.0f;
		}
		for (int l470 = 0; l470 < 2; l470 = faust_wrap_add(l470, 1)) {
			fRec477[l470] = 0.0f;
		}
		for (int l471 = 0; l471 < 2; l471 = faust_wrap_add(l471, 1)) {
			fRec478[l471] = 0.0f;
		}
		for (int l472 = 0; l472 < 2; l472 = faust_wrap_add(l472, 1)) {
			fRec479[l472] = 0.0f;
		}
		for (int l473 = 0; l473 < 2; l473 = faust_wrap_add(l473, 1)) {
			fRec480[l473] = 0.0f;
		}
		for (int l474 = 0; l474 < 2; l474 = faust_wrap_add(l474, 1)) {
			fRec481[l474] = 0.0f;
		}
		for (int l475 = 0; l475 < 2; l475 = faust_wrap_add(l475, 1)) {
			fRec482[l475] = 0.0f;
		}
		for (int l476 = 0; l476 < 2; l476 = faust_wrap_add(l476, 1)) {
			fRec483[l476] = 0.0f;
		}
		for (int l477 = 0; l477 < 2; l477 = faust_wrap_add(l477, 1)) {
			fRec484[l477] = 0.0f;
		}
		for (int l478 = 0; l478 < 2; l478 = faust_wrap_add(l478, 1)) {
			fRec485[l478] = 0.0f;
		}
		for (int l479 = 0; l479 < 2; l479 = faust_wrap_add(l479, 1)) {
			fRec486[l479] = 0.0f;
		}
		for (int l480 = 0; l480 < 2; l480 = faust_wrap_add(l480, 1)) {
			fRec487[l480] = 0.0f;
		}
		for (int l481 = 0; l481 < 2; l481 = faust_wrap_add(l481, 1)) {
			fRec488[l481] = 0.0f;
		}
		for (int l482 = 0; l482 < 2; l482 = faust_wrap_add(l482, 1)) {
			fRec489[l482] = 0.0f;
		}
		for (int l483 = 0; l483 < 2; l483 = faust_wrap_add(l483, 1)) {
			fRec490[l483] = 0.0f;
		}
		for (int l484 = 0; l484 < 2; l484 = faust_wrap_add(l484, 1)) {
			fRec491[l484] = 0.0f;
		}
		for (int l485 = 0; l485 < 2; l485 = faust_wrap_add(l485, 1)) {
			fRec492[l485] = 0.0f;
		}
		for (int l486 = 0; l486 < 2; l486 = faust_wrap_add(l486, 1)) {
			fRec493[l486] = 0.0f;
		}
		for (int l487 = 0; l487 < 2; l487 = faust_wrap_add(l487, 1)) {
			fRec494[l487] = 0.0f;
		}
		for (int l488 = 0; l488 < 2; l488 = faust_wrap_add(l488, 1)) {
			fRec495[l488] = 0.0f;
		}
		for (int l489 = 0; l489 < 2; l489 = faust_wrap_add(l489, 1)) {
			fRec496[l489] = 0.0f;
		}
		for (int l490 = 0; l490 < 2; l490 = faust_wrap_add(l490, 1)) {
			fRec497[l490] = 0.0f;
		}
		for (int l491 = 0; l491 < 2; l491 = faust_wrap_add(l491, 1)) {
			fRec498[l491] = 0.0f;
		}
		for (int l492 = 0; l492 < 2; l492 = faust_wrap_add(l492, 1)) {
			fRec499[l492] = 0.0f;
		}
		for (int l493 = 0; l493 < 2; l493 = faust_wrap_add(l493, 1)) {
			fRec500[l493] = 0.0f;
		}
		for (int l494 = 0; l494 < 2; l494 = faust_wrap_add(l494, 1)) {
			fRec501[l494] = 0.0f;
		}
		for (int l495 = 0; l495 < 2; l495 = faust_wrap_add(l495, 1)) {
			fRec502[l495] = 0.0f;
		}
		for (int l496 = 0; l496 < 2; l496 = faust_wrap_add(l496, 1)) {
			fRec503[l496] = 0.0f;
		}
		for (int l497 = 0; l497 < 2; l497 = faust_wrap_add(l497, 1)) {
			fRec504[l497] = 0.0f;
		}
		for (int l498 = 0; l498 < 2; l498 = faust_wrap_add(l498, 1)) {
			fRec505[l498] = 0.0f;
		}
		for (int l499 = 0; l499 < 2; l499 = faust_wrap_add(l499, 1)) {
			fRec506[l499] = 0.0f;
		}
		for (int l500 = 0; l500 < 2; l500 = faust_wrap_add(l500, 1)) {
			fRec507[l500] = 0.0f;
		}
		for (int l501 = 0; l501 < 2; l501 = faust_wrap_add(l501, 1)) {
			fRec508[l501] = 0.0f;
		}
		for (int l502 = 0; l502 < 2; l502 = faust_wrap_add(l502, 1)) {
			fRec509[l502] = 0.0f;
		}
		for (int l503 = 0; l503 < 2; l503 = faust_wrap_add(l503, 1)) {
			fRec510[l503] = 0.0f;
		}
		for (int l504 = 0; l504 < 2; l504 = faust_wrap_add(l504, 1)) {
			fRec511[l504] = 0.0f;
		}
		for (int l505 = 0; l505 < 2; l505 = faust_wrap_add(l505, 1)) {
			fRec512[l505] = 0.0f;
		}
		for (int l506 = 0; l506 < 2; l506 = faust_wrap_add(l506, 1)) {
			fRec513[l506] = 0.0f;
		}
		for (int l507 = 0; l507 < 2; l507 = faust_wrap_add(l507, 1)) {
			fRec514[l507] = 0.0f;
		}
		for (int l508 = 0; l508 < 2; l508 = faust_wrap_add(l508, 1)) {
			fRec515[l508] = 0.0f;
		}
		for (int l509 = 0; l509 < 2; l509 = faust_wrap_add(l509, 1)) {
			fRec516[l509] = 0.0f;
		}
		for (int l510 = 0; l510 < 2; l510 = faust_wrap_add(l510, 1)) {
			fRec517[l510] = 0.0f;
		}
		for (int l511 = 0; l511 < 2; l511 = faust_wrap_add(l511, 1)) {
			fRec518[l511] = 0.0f;
		}
		for (int l512 = 0; l512 < 2; l512 = faust_wrap_add(l512, 1)) {
			fRec519[l512] = 0.0f;
		}
		for (int l513 = 0; l513 < 2; l513 = faust_wrap_add(l513, 1)) {
			fRec520[l513] = 0.0f;
		}
		for (int l514 = 0; l514 < 2; l514 = faust_wrap_add(l514, 1)) {
			fRec521[l514] = 0.0f;
		}
		for (int l515 = 0; l515 < 2; l515 = faust_wrap_add(l515, 1)) {
			fRec522[l515] = 0.0f;
		}
		for (int l516 = 0; l516 < 2; l516 = faust_wrap_add(l516, 1)) {
			fRec523[l516] = 0.0f;
		}
		for (int l517 = 0; l517 < 2; l517 = faust_wrap_add(l517, 1)) {
			fRec524[l517] = 0.0f;
		}
		for (int l518 = 0; l518 < 2; l518 = faust_wrap_add(l518, 1)) {
			fRec525[l518] = 0.0f;
		}
		for (int l519 = 0; l519 < 2; l519 = faust_wrap_add(l519, 1)) {
			fRec526[l519] = 0.0f;
		}
		for (int l520 = 0; l520 < 2; l520 = faust_wrap_add(l520, 1)) {
			fRec527[l520] = 0.0f;
		}
		for (int l521 = 0; l521 < 2; l521 = faust_wrap_add(l521, 1)) {
			fRec528[l521] = 0.0f;
		}
		for (int l522 = 0; l522 < 2; l522 = faust_wrap_add(l522, 1)) {
			fRec529[l522] = 0.0f;
		}
		for (int l523 = 0; l523 < 2; l523 = faust_wrap_add(l523, 1)) {
			fRec530[l523] = 0.0f;
		}
		for (int l524 = 0; l524 < 2; l524 = faust_wrap_add(l524, 1)) {
			fRec531[l524] = 0.0f;
		}
		for (int l525 = 0; l525 < 2; l525 = faust_wrap_add(l525, 1)) {
			fRec532[l525] = 0.0f;
		}
		for (int l526 = 0; l526 < 2; l526 = faust_wrap_add(l526, 1)) {
			fRec533[l526] = 0.0f;
		}
		for (int l527 = 0; l527 < 2; l527 = faust_wrap_add(l527, 1)) {
			fRec534[l527] = 0.0f;
		}
		for (int l528 = 0; l528 < 2; l528 = faust_wrap_add(l528, 1)) {
			fRec535[l528] = 0.0f;
		}
		for (int l529 = 0; l529 < 2; l529 = faust_wrap_add(l529, 1)) {
			fRec536[l529] = 0.0f;
		}
		for (int l530 = 0; l530 < 2; l530 = faust_wrap_add(l530, 1)) {
			fRec537[l530] = 0.0f;
		}
		for (int l531 = 0; l531 < 2; l531 = faust_wrap_add(l531, 1)) {
			fRec538[l531] = 0.0f;
		}
		for (int l532 = 0; l532 < 2; l532 = faust_wrap_add(l532, 1)) {
			fRec539[l532] = 0.0f;
		}
		for (int l533 = 0; l533 < 2; l533 = faust_wrap_add(l533, 1)) {
			fRec540[l533] = 0.0f;
		}
		for (int l534 = 0; l534 < 2; l534 = faust_wrap_add(l534, 1)) {
			fRec541[l534] = 0.0f;
		}
		for (int l535 = 0; l535 < 2; l535 = faust_wrap_add(l535, 1)) {
			fRec542[l535] = 0.0f;
		}
		for (int l536 = 0; l536 < 2; l536 = faust_wrap_add(l536, 1)) {
			fRec543[l536] = 0.0f;
		}
		for (int l537 = 0; l537 < 2; l537 = faust_wrap_add(l537, 1)) {
			fRec544[l537] = 0.0f;
		}
		for (int l538 = 0; l538 < 2; l538 = faust_wrap_add(l538, 1)) {
			fRec545[l538] = 0.0f;
		}
		for (int l539 = 0; l539 < 2; l539 = faust_wrap_add(l539, 1)) {
			fRec546[l539] = 0.0f;
		}
		for (int l540 = 0; l540 < 2; l540 = faust_wrap_add(l540, 1)) {
			fRec547[l540] = 0.0f;
		}
		for (int l541 = 0; l541 < 2; l541 = faust_wrap_add(l541, 1)) {
			fRec548[l541] = 0.0f;
		}
		for (int l542 = 0; l542 < 2; l542 = faust_wrap_add(l542, 1)) {
			fRec549[l542] = 0.0f;
		}
		for (int l543 = 0; l543 < 2; l543 = faust_wrap_add(l543, 1)) {
			fRec550[l543] = 0.0f;
		}
		for (int l544 = 0; l544 < 2; l544 = faust_wrap_add(l544, 1)) {
			fRec551[l544] = 0.0f;
		}
		for (int l545 = 0; l545 < 2; l545 = faust_wrap_add(l545, 1)) {
			fRec552[l545] = 0.0f;
		}
		for (int l546 = 0; l546 < 2; l546 = faust_wrap_add(l546, 1)) {
			fRec553[l546] = 0.0f;
		}
		for (int l547 = 0; l547 < 2; l547 = faust_wrap_add(l547, 1)) {
			fRec554[l547] = 0.0f;
		}
		for (int l548 = 0; l548 < 2; l548 = faust_wrap_add(l548, 1)) {
			fRec555[l548] = 0.0f;
		}
		for (int l549 = 0; l549 < 2; l549 = faust_wrap_add(l549, 1)) {
			fRec556[l549] = 0.0f;
		}
		for (int l550 = 0; l550 < 2; l550 = faust_wrap_add(l550, 1)) {
			fRec557[l550] = 0.0f;
		}
		for (int l551 = 0; l551 < 2; l551 = faust_wrap_add(l551, 1)) {
			fRec558[l551] = 0.0f;
		}
		for (int l552 = 0; l552 < 2; l552 = faust_wrap_add(l552, 1)) {
			fRec559[l552] = 0.0f;
		}
		for (int l553 = 0; l553 < 2; l553 = faust_wrap_add(l553, 1)) {
			fRec560[l553] = 0.0f;
		}
		for (int l554 = 0; l554 < 2; l554 = faust_wrap_add(l554, 1)) {
			fRec561[l554] = 0.0f;
		}
		for (int l555 = 0; l555 < 2; l555 = faust_wrap_add(l555, 1)) {
			fRec562[l555] = 0.0f;
		}
		for (int l556 = 0; l556 < 2; l556 = faust_wrap_add(l556, 1)) {
			fRec563[l556] = 0.0f;
		}
		for (int l557 = 0; l557 < 2; l557 = faust_wrap_add(l557, 1)) {
			fRec564[l557] = 0.0f;
		}
		for (int l558 = 0; l558 < 2; l558 = faust_wrap_add(l558, 1)) {
			fRec565[l558] = 0.0f;
		}
		for (int l559 = 0; l559 < 2; l559 = faust_wrap_add(l559, 1)) {
			fRec566[l559] = 0.0f;
		}
		for (int l560 = 0; l560 < 2; l560 = faust_wrap_add(l560, 1)) {
			fRec567[l560] = 0.0f;
		}
		for (int l561 = 0; l561 < 2; l561 = faust_wrap_add(l561, 1)) {
			fRec568[l561] = 0.0f;
		}
		for (int l562 = 0; l562 < 2; l562 = faust_wrap_add(l562, 1)) {
			fRec569[l562] = 0.0f;
		}
		for (int l563 = 0; l563 < 2; l563 = faust_wrap_add(l563, 1)) {
			fRec570[l563] = 0.0f;
		}
		for (int l564 = 0; l564 < 2; l564 = faust_wrap_add(l564, 1)) {
			fRec571[l564] = 0.0f;
		}
		for (int l565 = 0; l565 < 2; l565 = faust_wrap_add(l565, 1)) {
			fRec572[l565] = 0.0f;
		}
		for (int l566 = 0; l566 < 2; l566 = faust_wrap_add(l566, 1)) {
			fRec573[l566] = 0.0f;
		}
		for (int l567 = 0; l567 < 2; l567 = faust_wrap_add(l567, 1)) {
			fRec574[l567] = 0.0f;
		}
		for (int l568 = 0; l568 < 2; l568 = faust_wrap_add(l568, 1)) {
			fRec575[l568] = 0.0f;
		}
		for (int l569 = 0; l569 < 2; l569 = faust_wrap_add(l569, 1)) {
			fRec576[l569] = 0.0f;
		}
		for (int l570 = 0; l570 < 2; l570 = faust_wrap_add(l570, 1)) {
			fRec577[l570] = 0.0f;
		}
		for (int l571 = 0; l571 < 2; l571 = faust_wrap_add(l571, 1)) {
			fRec578[l571] = 0.0f;
		}
		for (int l572 = 0; l572 < 2; l572 = faust_wrap_add(l572, 1)) {
			fRec579[l572] = 0.0f;
		}
		for (int l573 = 0; l573 < 2; l573 = faust_wrap_add(l573, 1)) {
			fRec580[l573] = 0.0f;
		}
		for (int l574 = 0; l574 < 2; l574 = faust_wrap_add(l574, 1)) {
			fRec581[l574] = 0.0f;
		}
		for (int l575 = 0; l575 < 2; l575 = faust_wrap_add(l575, 1)) {
			fRec582[l575] = 0.0f;
		}
		for (int l576 = 0; l576 < 2; l576 = faust_wrap_add(l576, 1)) {
			fRec583[l576] = 0.0f;
		}
		for (int l577 = 0; l577 < 2; l577 = faust_wrap_add(l577, 1)) {
			fRec584[l577] = 0.0f;
		}
		for (int l578 = 0; l578 < 2; l578 = faust_wrap_add(l578, 1)) {
			fRec585[l578] = 0.0f;
		}
		for (int l579 = 0; l579 < 2; l579 = faust_wrap_add(l579, 1)) {
			fRec586[l579] = 0.0f;
		}
		for (int l580 = 0; l580 < 2; l580 = faust_wrap_add(l580, 1)) {
			fRec587[l580] = 0.0f;
		}
		for (int l581 = 0; l581 < 2; l581 = faust_wrap_add(l581, 1)) {
			fRec588[l581] = 0.0f;
		}
		for (int l582 = 0; l582 < 2; l582 = faust_wrap_add(l582, 1)) {
			fRec589[l582] = 0.0f;
		}
		for (int l583 = 0; l583 < 2; l583 = faust_wrap_add(l583, 1)) {
			fRec590[l583] = 0.0f;
		}
		for (int l584 = 0; l584 < 2; l584 = faust_wrap_add(l584, 1)) {
			fRec591[l584] = 0.0f;
		}
		for (int l585 = 0; l585 < 2; l585 = faust_wrap_add(l585, 1)) {
			fRec592[l585] = 0.0f;
		}
		for (int l586 = 0; l586 < 2; l586 = faust_wrap_add(l586, 1)) {
			fRec593[l586] = 0.0f;
		}
		for (int l587 = 0; l587 < 2; l587 = faust_wrap_add(l587, 1)) {
			fRec594[l587] = 0.0f;
		}
		for (int l588 = 0; l588 < 2; l588 = faust_wrap_add(l588, 1)) {
			fRec595[l588] = 0.0f;
		}
		for (int l589 = 0; l589 < 2; l589 = faust_wrap_add(l589, 1)) {
			fRec596[l589] = 0.0f;
		}
		for (int l590 = 0; l590 < 2; l590 = faust_wrap_add(l590, 1)) {
			fRec597[l590] = 0.0f;
		}
		for (int l591 = 0; l591 < 2; l591 = faust_wrap_add(l591, 1)) {
			fRec598[l591] = 0.0f;
		}
		for (int l592 = 0; l592 < 2; l592 = faust_wrap_add(l592, 1)) {
			fRec599[l592] = 0.0f;
		}
		for (int l593 = 0; l593 < 2; l593 = faust_wrap_add(l593, 1)) {
			fRec600[l593] = 0.0f;
		}
		for (int l594 = 0; l594 < 2; l594 = faust_wrap_add(l594, 1)) {
			fRec601[l594] = 0.0f;
		}
		for (int l595 = 0; l595 < 2; l595 = faust_wrap_add(l595, 1)) {
			fRec602[l595] = 0.0f;
		}
		for (int l596 = 0; l596 < 2; l596 = faust_wrap_add(l596, 1)) {
			fRec603[l596] = 0.0f;
		}
		for (int l597 = 0; l597 < 2; l597 = faust_wrap_add(l597, 1)) {
			fRec604[l597] = 0.0f;
		}
		for (int l598 = 0; l598 < 2; l598 = faust_wrap_add(l598, 1)) {
			fRec605[l598] = 0.0f;
		}
		for (int l599 = 0; l599 < 2; l599 = faust_wrap_add(l599, 1)) {
			fRec606[l599] = 0.0f;
		}
		for (int l600 = 0; l600 < 2; l600 = faust_wrap_add(l600, 1)) {
			fRec607[l600] = 0.0f;
		}
		for (int l601 = 0; l601 < 2; l601 = faust_wrap_add(l601, 1)) {
			fRec608[l601] = 0.0f;
		}
		for (int l602 = 0; l602 < 2; l602 = faust_wrap_add(l602, 1)) {
			fRec609[l602] = 0.0f;
		}
		for (int l603 = 0; l603 < 2; l603 = faust_wrap_add(l603, 1)) {
			fRec610[l603] = 0.0f;
		}
		for (int l604 = 0; l604 < 2; l604 = faust_wrap_add(l604, 1)) {
			fRec611[l604] = 0.0f;
		}
		for (int l605 = 0; l605 < 2; l605 = faust_wrap_add(l605, 1)) {
			fRec612[l605] = 0.0f;
		}
		for (int l606 = 0; l606 < 2; l606 = faust_wrap_add(l606, 1)) {
			fRec613[l606] = 0.0f;
		}
		for (int l607 = 0; l607 < 2; l607 = faust_wrap_add(l607, 1)) {
			fRec614[l607] = 0.0f;
		}
		for (int l608 = 0; l608 < 2; l608 = faust_wrap_add(l608, 1)) {
			fRec615[l608] = 0.0f;
		}
		for (int l609 = 0; l609 < 2; l609 = faust_wrap_add(l609, 1)) {
			fRec616[l609] = 0.0f;
		}
		for (int l610 = 0; l610 < 2; l610 = faust_wrap_add(l610, 1)) {
			fRec617[l610] = 0.0f;
		}
		for (int l611 = 0; l611 < 2; l611 = faust_wrap_add(l611, 1)) {
			fRec618[l611] = 0.0f;
		}
		for (int l612 = 0; l612 < 2; l612 = faust_wrap_add(l612, 1)) {
			fRec619[l612] = 0.0f;
		}
		for (int l613 = 0; l613 < 2; l613 = faust_wrap_add(l613, 1)) {
			fRec620[l613] = 0.0f;
		}
		for (int l614 = 0; l614 < 2; l614 = faust_wrap_add(l614, 1)) {
			fRec621[l614] = 0.0f;
		}
		for (int l615 = 0; l615 < 2; l615 = faust_wrap_add(l615, 1)) {
			fRec622[l615] = 0.0f;
		}
		for (int l616 = 0; l616 < 2; l616 = faust_wrap_add(l616, 1)) {
			fRec623[l616] = 0.0f;
		}
		for (int l617 = 0; l617 < 2; l617 = faust_wrap_add(l617, 1)) {
			fRec624[l617] = 0.0f;
		}
		for (int l618 = 0; l618 < 2; l618 = faust_wrap_add(l618, 1)) {
			fRec625[l618] = 0.0f;
		}
		for (int l619 = 0; l619 < 2; l619 = faust_wrap_add(l619, 1)) {
			fRec626[l619] = 0.0f;
		}
		for (int l620 = 0; l620 < 2; l620 = faust_wrap_add(l620, 1)) {
			fRec627[l620] = 0.0f;
		}
		for (int l621 = 0; l621 < 2; l621 = faust_wrap_add(l621, 1)) {
			fRec628[l621] = 0.0f;
		}
		for (int l622 = 0; l622 < 2; l622 = faust_wrap_add(l622, 1)) {
			fRec629[l622] = 0.0f;
		}
		for (int l623 = 0; l623 < 2; l623 = faust_wrap_add(l623, 1)) {
			fRec630[l623] = 0.0f;
		}
		for (int l624 = 0; l624 < 2; l624 = faust_wrap_add(l624, 1)) {
			fRec631[l624] = 0.0f;
		}
		for (int l625 = 0; l625 < 2; l625 = faust_wrap_add(l625, 1)) {
			fRec632[l625] = 0.0f;
		}
		for (int l626 = 0; l626 < 2; l626 = faust_wrap_add(l626, 1)) {
			fRec633[l626] = 0.0f;
		}
		for (int l627 = 0; l627 < 2; l627 = faust_wrap_add(l627, 1)) {
			fRec634[l627] = 0.0f;
		}
		for (int l628 = 0; l628 < 2; l628 = faust_wrap_add(l628, 1)) {
			fRec635[l628] = 0.0f;
		}
		for (int l629 = 0; l629 < 2; l629 = faust_wrap_add(l629, 1)) {
			fRec636[l629] = 0.0f;
		}
		for (int l630 = 0; l630 < 2; l630 = faust_wrap_add(l630, 1)) {
			fRec637[l630] = 0.0f;
		}
		for (int l631 = 0; l631 < 2; l631 = faust_wrap_add(l631, 1)) {
			fRec638[l631] = 0.0f;
		}
		for (int l632 = 0; l632 < 2; l632 = faust_wrap_add(l632, 1)) {
			fRec639[l632] = 0.0f;
		}
		for (int l633 = 0; l633 < 2; l633 = faust_wrap_add(l633, 1)) {
			fRec640[l633] = 0.0f;
		}
		for (int l634 = 0; l634 < 2; l634 = faust_wrap_add(l634, 1)) {
			fRec641[l634] = 0.0f;
		}
		for (int l635 = 0; l635 < 2; l635 = faust_wrap_add(l635, 1)) {
			fRec642[l635] = 0.0f;
		}
		for (int l636 = 0; l636 < 2; l636 = faust_wrap_add(l636, 1)) {
			fRec643[l636] = 0.0f;
		}
		for (int l637 = 0; l637 < 2; l637 = faust_wrap_add(l637, 1)) {
			fRec644[l637] = 0.0f;
		}
		for (int l638 = 0; l638 < 2; l638 = faust_wrap_add(l638, 1)) {
			fRec645[l638] = 0.0f;
		}
		for (int l639 = 0; l639 < 2; l639 = faust_wrap_add(l639, 1)) {
			fRec646[l639] = 0.0f;
		}
		for (int l640 = 0; l640 < 2; l640 = faust_wrap_add(l640, 1)) {
			fRec647[l640] = 0.0f;
		}
		for (int l641 = 0; l641 < 2; l641 = faust_wrap_add(l641, 1)) {
			fRec648[l641] = 0.0f;
		}
		for (int l642 = 0; l642 < 2; l642 = faust_wrap_add(l642, 1)) {
			fRec649[l642] = 0.0f;
		}
		for (int l643 = 0; l643 < 2; l643 = faust_wrap_add(l643, 1)) {
			fRec650[l643] = 0.0f;
		}
		for (int l644 = 0; l644 < 2; l644 = faust_wrap_add(l644, 1)) {
			fRec651[l644] = 0.0f;
		}
		for (int l645 = 0; l645 < 2; l645 = faust_wrap_add(l645, 1)) {
			fRec652[l645] = 0.0f;
		}
		for (int l646 = 0; l646 < 2; l646 = faust_wrap_add(l646, 1)) {
			fRec653[l646] = 0.0f;
		}
		for (int l647 = 0; l647 < 2; l647 = faust_wrap_add(l647, 1)) {
			fRec654[l647] = 0.0f;
		}
		for (int l648 = 0; l648 < 2; l648 = faust_wrap_add(l648, 1)) {
			fRec655[l648] = 0.0f;
		}
		for (int l649 = 0; l649 < 2; l649 = faust_wrap_add(l649, 1)) {
			fRec656[l649] = 0.0f;
		}
		for (int l650 = 0; l650 < 2; l650 = faust_wrap_add(l650, 1)) {
			fRec657[l650] = 0.0f;
		}
		for (int l651 = 0; l651 < 2; l651 = faust_wrap_add(l651, 1)) {
			fRec658[l651] = 0.0f;
		}
		for (int l652 = 0; l652 < 2; l652 = faust_wrap_add(l652, 1)) {
			fRec659[l652] = 0.0f;
		}
		for (int l653 = 0; l653 < 2; l653 = faust_wrap_add(l653, 1)) {
			fRec660[l653] = 0.0f;
		}
		for (int l654 = 0; l654 < 2; l654 = faust_wrap_add(l654, 1)) {
			fRec661[l654] = 0.0f;
		}
		for (int l655 = 0; l655 < 2; l655 = faust_wrap_add(l655, 1)) {
			fRec662[l655] = 0.0f;
		}
		for (int l656 = 0; l656 < 2; l656 = faust_wrap_add(l656, 1)) {
			fRec663[l656] = 0.0f;
		}
		for (int l657 = 0; l657 < 2; l657 = faust_wrap_add(l657, 1)) {
			fRec664[l657] = 0.0f;
		}
		for (int l658 = 0; l658 < 2; l658 = faust_wrap_add(l658, 1)) {
			fRec665[l658] = 0.0f;
		}
		for (int l659 = 0; l659 < 2; l659 = faust_wrap_add(l659, 1)) {
			fRec666[l659] = 0.0f;
		}
		for (int l660 = 0; l660 < 2; l660 = faust_wrap_add(l660, 1)) {
			fRec667[l660] = 0.0f;
		}
		for (int l661 = 0; l661 < 2; l661 = faust_wrap_add(l661, 1)) {
			fRec345[l661] = 0.0f;
		}
		for (int l662 = 0; l662 < 2; l662 = faust_wrap_add(l662, 1)) {
			fRec346[l662] = 0.0f;
		}
		for (int l663 = 0; l663 < 2; l663 = faust_wrap_add(l663, 1)) {
			fRec668[l663] = 0.0f;
		}
		for (int l664 = 0; l664 < 2; l664 = faust_wrap_add(l664, 1)) {
			fRec669[l664] = 0.0f;
		}
		for (int l665 = 0; l665 < 2; l665 = faust_wrap_add(l665, 1)) {
			fRec670[l665] = 0.0f;
		}
		for (int l666 = 0; l666 < 2; l666 = faust_wrap_add(l666, 1)) {
			fRec343[l666] = 0.0f;
		}
		for (int l667 = 0; l667 < 2; l667 = faust_wrap_add(l667, 1)) {
			fRec344[l667] = 0.0f;
		}
		for (int l668 = 0; l668 < 2; l668 = faust_wrap_add(l668, 1)) {
			fRec671[l668] = 0.0f;
		}
		for (int l669 = 0; l669 < 2; l669 = faust_wrap_add(l669, 1)) {
			fRec672[l669] = 0.0f;
		}
		for (int l670 = 0; l670 < 2; l670 = faust_wrap_add(l670, 1)) {
			fRec342[l670] = 0.0f;
		}
		for (int l671 = 0; l671 < 2; l671 = faust_wrap_add(l671, 1)) {
			fRec340[l671] = 0.0f;
		}
		for (int l672 = 0; l672 < 2; l672 = faust_wrap_add(l672, 1)) {
			fRec341[l672] = 0.0f;
		}
		for (int l673 = 0; l673 < 2; l673 = faust_wrap_add(l673, 1)) {
			fRec673[l673] = 0.0f;
		}
		for (int l674 = 0; l674 < 2; l674 = faust_wrap_add(l674, 1)) {
			fRec674[l674] = 0.0f;
		}
		for (int l675 = 0; l675 < 2; l675 = faust_wrap_add(l675, 1)) {
			fRec675[l675] = 0.0f;
		}
		for (int l676 = 0; l676 < 2; l676 = faust_wrap_add(l676, 1)) {
			fRec676[l676] = 0.0f;
		}
		for (int l677 = 0; l677 < 2; l677 = faust_wrap_add(l677, 1)) {
			fRec677[l677] = 0.0f;
		}
		for (int l678 = 0; l678 < 2; l678 = faust_wrap_add(l678, 1)) {
			fVec1[l678] = 0.0f;
		}
		for (int l679 = 0; l679 < 2; l679 = faust_wrap_add(l679, 1)) {
			fRec678[l679] = 0.0f;
		}
		for (int l680 = 0; l680 < 2; l680 = faust_wrap_add(l680, 1)) {
			fRec339[l680] = 0.0f;
		}
		for (int l681 = 0; l681 < 2; l681 = faust_wrap_add(l681, 1)) {
			fVec2[l681] = 0.0f;
		}
		for (int l682 = 0; l682 < 2; l682 = faust_wrap_add(l682, 1)) {
			fRec679[l682] = 0.0f;
		}
		IOTA0 = 0;
		for (int l683 = 0; l683 < 1024; l683 = faust_wrap_add(l683, 1)) {
			fVec3[l683] = 0.0f;
		}
		for (int l684 = 0; l684 < 1024; l684 = faust_wrap_add(l684, 1)) {
			fVec4[l684] = 0.0f;
		}
		for (int l685 = 0; l685 < 2; l685 = faust_wrap_add(l685, 1)) {
			iRec681[l685] = 0;
		}
		for (int l686 = 0; l686 < 2; l686 = faust_wrap_add(l686, 1)) {
			fRec682[l686] = 0.0f;
		}
		for (int l687 = 0; l687 < 2; l687 = faust_wrap_add(l687, 1)) {
			fRec683[l687] = 0.0f;
		}
		for (int l688 = 0; l688 < 2; l688 = faust_wrap_add(l688, 1)) {
			fRec680[l688] = 0.0f;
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
		ui_interface->addCheckButton("band_0", &fCheckbox35);
		ui_interface->addCheckButton("band_1", &fCheckbox34);
		ui_interface->addCheckButton("band_10", &fCheckbox25);
		ui_interface->addCheckButton("band_11", &fCheckbox24);
		ui_interface->addCheckButton("band_12", &fCheckbox23);
		ui_interface->addCheckButton("band_13", &fCheckbox22);
		ui_interface->addCheckButton("band_14", &fCheckbox21);
		ui_interface->addCheckButton("band_15", &fCheckbox20);
		ui_interface->addCheckButton("band_16", &fCheckbox19);
		ui_interface->addCheckButton("band_17", &fCheckbox18);
		ui_interface->addCheckButton("band_18", &fCheckbox17);
		ui_interface->addCheckButton("band_19", &fCheckbox16);
		ui_interface->addCheckButton("band_2", &fCheckbox33);
		ui_interface->addCheckButton("band_20", &fCheckbox15);
		ui_interface->addCheckButton("band_21", &fCheckbox14);
		ui_interface->addCheckButton("band_22", &fCheckbox13);
		ui_interface->addCheckButton("band_23", &fCheckbox12);
		ui_interface->addCheckButton("band_24", &fCheckbox11);
		ui_interface->addCheckButton("band_25", &fCheckbox10);
		ui_interface->addCheckButton("band_26", &fCheckbox9);
		ui_interface->addCheckButton("band_27", &fCheckbox8);
		ui_interface->addCheckButton("band_28", &fCheckbox7);
		ui_interface->addCheckButton("band_29", &fCheckbox6);
		ui_interface->addCheckButton("band_3", &fCheckbox32);
		ui_interface->addCheckButton("band_30", &fCheckbox5);
		ui_interface->addCheckButton("band_31", &fCheckbox4);
		ui_interface->addCheckButton("band_4", &fCheckbox31);
		ui_interface->addCheckButton("band_5", &fCheckbox30);
		ui_interface->addCheckButton("band_6", &fCheckbox29);
		ui_interface->addCheckButton("band_7", &fCheckbox28);
		ui_interface->addCheckButton("band_8", &fCheckbox27);
		ui_interface->addCheckButton("band_9", &fCheckbox26);
		ui_interface->addHorizontalSlider("bass", &fHslider0, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addCheckButton("clarity", &fCheckbox2);
		ui_interface->addCheckButton("compressor", &fCheckbox1);
		ui_interface->addHorizontalSlider("compressor_ratio", &fHslider99, FAUSTFLOAT(2.0f), FAUSTFLOAT(1.0f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("compressor_threshold", &fHslider100, FAUSTFLOAT(-18.0f), FAUSTFLOAT(-6e+01f), FAUSTFLOAT(0.0f), FAUSTFLOAT(0.1f));
		ui_interface->addCheckButton("dynamic_bass", &fCheckbox36);
		ui_interface->addHorizontalSlider("freq_0", &fHslider94, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_1", &fHslider91, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_10", &fHslider64, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_11", &fHslider61, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_12", &fHslider58, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_13", &fHslider55, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_14", &fHslider52, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_15", &fHslider49, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_16", &fHslider46, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_17", &fHslider43, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_18", &fHslider40, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_19", &fHslider37, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_2", &fHslider88, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_20", &fHslider34, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_21", &fHslider31, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_22", &fHslider28, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_23", &fHslider25, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_24", &fHslider22, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_25", &fHslider19, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_26", &fHslider16, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_27", &fHslider13, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_28", &fHslider10, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_29", &fHslider7, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_3", &fHslider85, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_30", &fHslider4, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_31", &fHslider1, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_4", &fHslider82, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_5", &fHslider79, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_6", &fHslider76, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_7", &fHslider73, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_8", &fHslider70, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("freq_9", &fHslider67, FAUSTFLOAT(1e+03f), FAUSTFLOAT(2e+01f), FAUSTFLOAT(2e+04f), FAUSTFLOAT(0.1f));
		ui_interface->addHorizontalSlider("gain_0", &fHslider95, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_1", &fHslider92, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_10", &fHslider65, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_11", &fHslider62, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_12", &fHslider59, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_13", &fHslider56, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_14", &fHslider53, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_15", &fHslider50, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_16", &fHslider47, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_17", &fHslider44, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_18", &fHslider41, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_19", &fHslider38, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_2", &fHslider89, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_20", &fHslider35, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_21", &fHslider32, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_22", &fHslider29, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_23", &fHslider26, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_24", &fHslider23, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_25", &fHslider20, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_26", &fHslider17, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_27", &fHslider14, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_28", &fHslider11, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_29", &fHslider8, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_3", &fHslider86, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_30", &fHslider5, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_31", &fHslider2, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_4", &fHslider83, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_5", &fHslider80, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_6", &fHslider77, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_7", &fHslider74, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_8", &fHslider71, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("gain_9", &fHslider68, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(12.0f), FAUSTFLOAT(0.01f));
		ui_interface->addCheckButton("limiter", &fCheckbox0);
		ui_interface->addCheckButton("loudness", &fCheckbox3);
		ui_interface->addHorizontalSlider("preamp", &fHslider97, FAUSTFLOAT(0.0f), FAUSTFLOAT(-12.0f), FAUSTFLOAT(6.0f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_0", &fHslider96, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_1", &fHslider93, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_10", &fHslider66, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_11", &fHslider63, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_12", &fHslider60, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_13", &fHslider57, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_14", &fHslider54, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_15", &fHslider51, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_16", &fHslider48, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_17", &fHslider45, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_18", &fHslider42, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_19", &fHslider39, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_2", &fHslider90, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_20", &fHslider36, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_21", &fHslider33, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_22", &fHslider30, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_23", &fHslider27, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_24", &fHslider24, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_25", &fHslider21, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_26", &fHslider18, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_27", &fHslider15, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_28", &fHslider12, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_29", &fHslider9, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_3", &fHslider87, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_30", &fHslider6, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_31", &fHslider3, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_4", &fHslider84, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_5", &fHslider81, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_6", &fHslider78, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_7", &fHslider75, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_8", &fHslider72, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("q_9", &fHslider69, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.1f), FAUSTFLOAT(1e+01f), FAUSTFLOAT(0.01f));
		ui_interface->addHorizontalSlider("stereo_width", &fHslider98, FAUSTFLOAT(1.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(2.0f), FAUSTFLOAT(0.01f));
		ui_interface->addNumEntry("type_0", &fEntry31, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_1", &fEntry30, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_10", &fEntry21, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_11", &fEntry20, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_12", &fEntry19, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_13", &fEntry18, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_14", &fEntry17, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_15", &fEntry16, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_16", &fEntry15, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_17", &fEntry14, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_18", &fEntry13, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_19", &fEntry12, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_2", &fEntry29, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_20", &fEntry11, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_21", &fEntry10, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_22", &fEntry9, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_23", &fEntry8, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_24", &fEntry7, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_25", &fEntry6, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_26", &fEntry5, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_27", &fEntry4, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_28", &fEntry3, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_29", &fEntry2, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_3", &fEntry28, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_30", &fEntry1, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_31", &fEntry0, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_4", &fEntry27, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_5", &fEntry26, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_6", &fEntry25, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_7", &fEntry24, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_8", &fEntry23, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
		ui_interface->addNumEntry("type_9", &fEntry22, FAUSTFLOAT(0.0f), FAUSTFLOAT(0.0f), FAUSTFLOAT(5.0f), FAUSTFLOAT(1.0f));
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
		float fSlow20 = fConst28 * (fSlow17 / fSlow18);
		float fSlow21 = ((iSlow15) ? fSlow20 : fSlow19);
		float fSlow22 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow13 * (fSlow21 + fSlow13) + 1.0f));
		int iSlow23 = static_cast<int>(1.0f - static_cast<float>(fCheckbox5));
		int iSlow24 = static_cast<int>(static_cast<float>(fEntry1));
		int iSlow25 = iSlow24 >= 3;
		int iSlow26 = iSlow24 >= 2;
		int iSlow27 = iSlow24 >= 1;
		float fSlow28 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider4), fConst27));
		float fSlow29 = std::max<float>(0.001f, std::min<float>(fSlow28, fConst1));
		float fSlow30 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow29, 1.5676547f)));
		float fSlow31 = static_cast<float>(fHslider5);
		int iSlow32 = fSlow31 > 0.0f;
		float fSlow33 = std::max<float>(static_cast<float>(fHslider6), 0.1f);
		float fSlow34 = std::max<float>(fSlow28 / fSlow33, 1.0f);
		float fSlow35 = std::sin(fConst28 * fSlow29);
		float fSlow36 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow31)) * fSlow34 / fSlow35);
		float fSlow37 = fConst28 * (fSlow34 / fSlow35);
		float fSlow38 = ((iSlow32) ? fSlow37 : fSlow36);
		float fSlow39 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow30 * (fSlow38 + fSlow30) + 1.0f));
		int iSlow40 = static_cast<int>(1.0f - static_cast<float>(fCheckbox6));
		int iSlow41 = static_cast<int>(static_cast<float>(fEntry2));
		int iSlow42 = iSlow41 >= 3;
		int iSlow43 = iSlow41 >= 2;
		int iSlow44 = iSlow41 >= 1;
		float fSlow45 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider7), fConst27));
		float fSlow46 = std::max<float>(0.001f, std::min<float>(fSlow45, fConst1));
		float fSlow47 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow46, 1.5676547f)));
		float fSlow48 = static_cast<float>(fHslider8);
		int iSlow49 = fSlow48 > 0.0f;
		float fSlow50 = std::max<float>(static_cast<float>(fHslider9), 0.1f);
		float fSlow51 = std::max<float>(fSlow45 / fSlow50, 1.0f);
		float fSlow52 = std::sin(fConst28 * fSlow46);
		float fSlow53 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow48)) * fSlow51 / fSlow52);
		float fSlow54 = fConst28 * (fSlow51 / fSlow52);
		float fSlow55 = ((iSlow49) ? fSlow54 : fSlow53);
		float fSlow56 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow47 * (fSlow55 + fSlow47) + 1.0f));
		int iSlow57 = static_cast<int>(1.0f - static_cast<float>(fCheckbox7));
		int iSlow58 = static_cast<int>(static_cast<float>(fEntry3));
		int iSlow59 = iSlow58 >= 3;
		int iSlow60 = iSlow58 >= 2;
		int iSlow61 = iSlow58 >= 1;
		float fSlow62 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider10), fConst27));
		float fSlow63 = std::max<float>(0.001f, std::min<float>(fSlow62, fConst1));
		float fSlow64 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow63, 1.5676547f)));
		float fSlow65 = static_cast<float>(fHslider11);
		int iSlow66 = fSlow65 > 0.0f;
		float fSlow67 = std::max<float>(static_cast<float>(fHslider12), 0.1f);
		float fSlow68 = std::max<float>(fSlow62 / fSlow67, 1.0f);
		float fSlow69 = std::sin(fConst28 * fSlow63);
		float fSlow70 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow65)) * fSlow68 / fSlow69);
		float fSlow71 = fConst28 * (fSlow68 / fSlow69);
		float fSlow72 = ((iSlow66) ? fSlow71 : fSlow70);
		float fSlow73 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow64 * (fSlow72 + fSlow64) + 1.0f));
		int iSlow74 = static_cast<int>(1.0f - static_cast<float>(fCheckbox8));
		int iSlow75 = static_cast<int>(static_cast<float>(fEntry4));
		int iSlow76 = iSlow75 >= 3;
		int iSlow77 = iSlow75 >= 2;
		int iSlow78 = iSlow75 >= 1;
		float fSlow79 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider13), fConst27));
		float fSlow80 = std::max<float>(0.001f, std::min<float>(fSlow79, fConst1));
		float fSlow81 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow80, 1.5676547f)));
		float fSlow82 = static_cast<float>(fHslider14);
		int iSlow83 = fSlow82 > 0.0f;
		float fSlow84 = std::max<float>(static_cast<float>(fHslider15), 0.1f);
		float fSlow85 = std::max<float>(fSlow79 / fSlow84, 1.0f);
		float fSlow86 = std::sin(fConst28 * fSlow80);
		float fSlow87 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow82)) * fSlow85 / fSlow86);
		float fSlow88 = fConst28 * (fSlow85 / fSlow86);
		float fSlow89 = ((iSlow83) ? fSlow88 : fSlow87);
		float fSlow90 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow81 * (fSlow89 + fSlow81) + 1.0f));
		int iSlow91 = static_cast<int>(1.0f - static_cast<float>(fCheckbox9));
		int iSlow92 = static_cast<int>(static_cast<float>(fEntry5));
		int iSlow93 = iSlow92 >= 3;
		int iSlow94 = iSlow92 >= 2;
		int iSlow95 = iSlow92 >= 1;
		float fSlow96 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider16), fConst27));
		float fSlow97 = std::max<float>(0.001f, std::min<float>(fSlow96, fConst1));
		float fSlow98 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow97, 1.5676547f)));
		float fSlow99 = static_cast<float>(fHslider17);
		int iSlow100 = fSlow99 > 0.0f;
		float fSlow101 = std::max<float>(static_cast<float>(fHslider18), 0.1f);
		float fSlow102 = std::max<float>(fSlow96 / fSlow101, 1.0f);
		float fSlow103 = std::sin(fConst28 * fSlow97);
		float fSlow104 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow99)) * fSlow102 / fSlow103);
		float fSlow105 = fConst28 * (fSlow102 / fSlow103);
		float fSlow106 = ((iSlow100) ? fSlow105 : fSlow104);
		float fSlow107 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow98 * (fSlow106 + fSlow98) + 1.0f));
		int iSlow108 = static_cast<int>(1.0f - static_cast<float>(fCheckbox10));
		int iSlow109 = static_cast<int>(static_cast<float>(fEntry6));
		int iSlow110 = iSlow109 >= 3;
		int iSlow111 = iSlow109 >= 2;
		int iSlow112 = iSlow109 >= 1;
		float fSlow113 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider19), fConst27));
		float fSlow114 = std::max<float>(0.001f, std::min<float>(fSlow113, fConst1));
		float fSlow115 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow114, 1.5676547f)));
		float fSlow116 = static_cast<float>(fHslider20);
		int iSlow117 = fSlow116 > 0.0f;
		float fSlow118 = std::max<float>(static_cast<float>(fHslider21), 0.1f);
		float fSlow119 = std::max<float>(fSlow113 / fSlow118, 1.0f);
		float fSlow120 = std::sin(fConst28 * fSlow114);
		float fSlow121 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow116)) * fSlow119 / fSlow120);
		float fSlow122 = fConst28 * (fSlow119 / fSlow120);
		float fSlow123 = ((iSlow117) ? fSlow122 : fSlow121);
		float fSlow124 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow115 * (fSlow123 + fSlow115) + 1.0f));
		int iSlow125 = static_cast<int>(1.0f - static_cast<float>(fCheckbox11));
		int iSlow126 = static_cast<int>(static_cast<float>(fEntry7));
		int iSlow127 = iSlow126 >= 3;
		int iSlow128 = iSlow126 >= 2;
		int iSlow129 = iSlow126 >= 1;
		float fSlow130 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider22), fConst27));
		float fSlow131 = std::max<float>(0.001f, std::min<float>(fSlow130, fConst1));
		float fSlow132 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow131, 1.5676547f)));
		float fSlow133 = static_cast<float>(fHslider23);
		int iSlow134 = fSlow133 > 0.0f;
		float fSlow135 = std::max<float>(static_cast<float>(fHslider24), 0.1f);
		float fSlow136 = std::max<float>(fSlow130 / fSlow135, 1.0f);
		float fSlow137 = std::sin(fConst28 * fSlow131);
		float fSlow138 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow133)) * fSlow136 / fSlow137);
		float fSlow139 = fConst28 * (fSlow136 / fSlow137);
		float fSlow140 = ((iSlow134) ? fSlow139 : fSlow138);
		float fSlow141 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow132 * (fSlow140 + fSlow132) + 1.0f));
		int iSlow142 = static_cast<int>(1.0f - static_cast<float>(fCheckbox12));
		int iSlow143 = static_cast<int>(static_cast<float>(fEntry8));
		int iSlow144 = iSlow143 >= 3;
		int iSlow145 = iSlow143 >= 2;
		int iSlow146 = iSlow143 >= 1;
		float fSlow147 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider25), fConst27));
		float fSlow148 = std::max<float>(0.001f, std::min<float>(fSlow147, fConst1));
		float fSlow149 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow148, 1.5676547f)));
		float fSlow150 = static_cast<float>(fHslider26);
		int iSlow151 = fSlow150 > 0.0f;
		float fSlow152 = std::max<float>(static_cast<float>(fHslider27), 0.1f);
		float fSlow153 = std::max<float>(fSlow147 / fSlow152, 1.0f);
		float fSlow154 = std::sin(fConst28 * fSlow148);
		float fSlow155 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow150)) * fSlow153 / fSlow154);
		float fSlow156 = fConst28 * (fSlow153 / fSlow154);
		float fSlow157 = ((iSlow151) ? fSlow156 : fSlow155);
		float fSlow158 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow149 * (fSlow157 + fSlow149) + 1.0f));
		int iSlow159 = static_cast<int>(1.0f - static_cast<float>(fCheckbox13));
		int iSlow160 = static_cast<int>(static_cast<float>(fEntry9));
		int iSlow161 = iSlow160 >= 3;
		int iSlow162 = iSlow160 >= 2;
		int iSlow163 = iSlow160 >= 1;
		float fSlow164 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider28), fConst27));
		float fSlow165 = std::max<float>(0.001f, std::min<float>(fSlow164, fConst1));
		float fSlow166 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow165, 1.5676547f)));
		float fSlow167 = static_cast<float>(fHslider29);
		int iSlow168 = fSlow167 > 0.0f;
		float fSlow169 = std::max<float>(static_cast<float>(fHslider30), 0.1f);
		float fSlow170 = std::max<float>(fSlow164 / fSlow169, 1.0f);
		float fSlow171 = std::sin(fConst28 * fSlow165);
		float fSlow172 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow167)) * fSlow170 / fSlow171);
		float fSlow173 = fConst28 * (fSlow170 / fSlow171);
		float fSlow174 = ((iSlow168) ? fSlow173 : fSlow172);
		float fSlow175 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow166 * (fSlow174 + fSlow166) + 1.0f));
		int iSlow176 = static_cast<int>(1.0f - static_cast<float>(fCheckbox14));
		int iSlow177 = static_cast<int>(static_cast<float>(fEntry10));
		int iSlow178 = iSlow177 >= 3;
		int iSlow179 = iSlow177 >= 2;
		int iSlow180 = iSlow177 >= 1;
		float fSlow181 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider31), fConst27));
		float fSlow182 = std::max<float>(0.001f, std::min<float>(fSlow181, fConst1));
		float fSlow183 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow182, 1.5676547f)));
		float fSlow184 = static_cast<float>(fHslider32);
		int iSlow185 = fSlow184 > 0.0f;
		float fSlow186 = std::max<float>(static_cast<float>(fHslider33), 0.1f);
		float fSlow187 = std::max<float>(fSlow181 / fSlow186, 1.0f);
		float fSlow188 = std::sin(fConst28 * fSlow182);
		float fSlow189 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow184)) * fSlow187 / fSlow188);
		float fSlow190 = fConst28 * (fSlow187 / fSlow188);
		float fSlow191 = ((iSlow185) ? fSlow190 : fSlow189);
		float fSlow192 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow183 * (fSlow191 + fSlow183) + 1.0f));
		int iSlow193 = static_cast<int>(1.0f - static_cast<float>(fCheckbox15));
		int iSlow194 = static_cast<int>(static_cast<float>(fEntry11));
		int iSlow195 = iSlow194 >= 3;
		int iSlow196 = iSlow194 >= 2;
		int iSlow197 = iSlow194 >= 1;
		float fSlow198 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider34), fConst27));
		float fSlow199 = std::max<float>(0.001f, std::min<float>(fSlow198, fConst1));
		float fSlow200 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow199, 1.5676547f)));
		float fSlow201 = static_cast<float>(fHslider35);
		int iSlow202 = fSlow201 > 0.0f;
		float fSlow203 = std::max<float>(static_cast<float>(fHslider36), 0.1f);
		float fSlow204 = std::max<float>(fSlow198 / fSlow203, 1.0f);
		float fSlow205 = std::sin(fConst28 * fSlow199);
		float fSlow206 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow201)) * fSlow204 / fSlow205);
		float fSlow207 = fConst28 * (fSlow204 / fSlow205);
		float fSlow208 = ((iSlow202) ? fSlow207 : fSlow206);
		float fSlow209 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow200 * (fSlow208 + fSlow200) + 1.0f));
		int iSlow210 = static_cast<int>(1.0f - static_cast<float>(fCheckbox16));
		int iSlow211 = static_cast<int>(static_cast<float>(fEntry12));
		int iSlow212 = iSlow211 >= 3;
		int iSlow213 = iSlow211 >= 2;
		int iSlow214 = iSlow211 >= 1;
		float fSlow215 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider37), fConst27));
		float fSlow216 = std::max<float>(0.001f, std::min<float>(fSlow215, fConst1));
		float fSlow217 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow216, 1.5676547f)));
		float fSlow218 = static_cast<float>(fHslider38);
		int iSlow219 = fSlow218 > 0.0f;
		float fSlow220 = std::max<float>(static_cast<float>(fHslider39), 0.1f);
		float fSlow221 = std::max<float>(fSlow215 / fSlow220, 1.0f);
		float fSlow222 = std::sin(fConst28 * fSlow216);
		float fSlow223 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow218)) * fSlow221 / fSlow222);
		float fSlow224 = fConst28 * (fSlow221 / fSlow222);
		float fSlow225 = ((iSlow219) ? fSlow224 : fSlow223);
		float fSlow226 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow217 * (fSlow225 + fSlow217) + 1.0f));
		int iSlow227 = static_cast<int>(1.0f - static_cast<float>(fCheckbox17));
		int iSlow228 = static_cast<int>(static_cast<float>(fEntry13));
		int iSlow229 = iSlow228 >= 3;
		int iSlow230 = iSlow228 >= 2;
		int iSlow231 = iSlow228 >= 1;
		float fSlow232 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider40), fConst27));
		float fSlow233 = std::max<float>(0.001f, std::min<float>(fSlow232, fConst1));
		float fSlow234 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow233, 1.5676547f)));
		float fSlow235 = static_cast<float>(fHslider41);
		int iSlow236 = fSlow235 > 0.0f;
		float fSlow237 = std::max<float>(static_cast<float>(fHslider42), 0.1f);
		float fSlow238 = std::max<float>(fSlow232 / fSlow237, 1.0f);
		float fSlow239 = std::sin(fConst28 * fSlow233);
		float fSlow240 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow235)) * fSlow238 / fSlow239);
		float fSlow241 = fConst28 * (fSlow238 / fSlow239);
		float fSlow242 = ((iSlow236) ? fSlow241 : fSlow240);
		float fSlow243 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow234 * (fSlow242 + fSlow234) + 1.0f));
		int iSlow244 = static_cast<int>(1.0f - static_cast<float>(fCheckbox18));
		int iSlow245 = static_cast<int>(static_cast<float>(fEntry14));
		int iSlow246 = iSlow245 >= 3;
		int iSlow247 = iSlow245 >= 2;
		int iSlow248 = iSlow245 >= 1;
		float fSlow249 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider43), fConst27));
		float fSlow250 = std::max<float>(0.001f, std::min<float>(fSlow249, fConst1));
		float fSlow251 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow250, 1.5676547f)));
		float fSlow252 = static_cast<float>(fHslider44);
		int iSlow253 = fSlow252 > 0.0f;
		float fSlow254 = std::max<float>(static_cast<float>(fHslider45), 0.1f);
		float fSlow255 = std::max<float>(fSlow249 / fSlow254, 1.0f);
		float fSlow256 = std::sin(fConst28 * fSlow250);
		float fSlow257 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow252)) * fSlow255 / fSlow256);
		float fSlow258 = fConst28 * (fSlow255 / fSlow256);
		float fSlow259 = ((iSlow253) ? fSlow258 : fSlow257);
		float fSlow260 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow251 * (fSlow259 + fSlow251) + 1.0f));
		int iSlow261 = static_cast<int>(1.0f - static_cast<float>(fCheckbox19));
		int iSlow262 = static_cast<int>(static_cast<float>(fEntry15));
		int iSlow263 = iSlow262 >= 3;
		int iSlow264 = iSlow262 >= 2;
		int iSlow265 = iSlow262 >= 1;
		float fSlow266 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider46), fConst27));
		float fSlow267 = std::max<float>(0.001f, std::min<float>(fSlow266, fConst1));
		float fSlow268 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow267, 1.5676547f)));
		float fSlow269 = static_cast<float>(fHslider47);
		int iSlow270 = fSlow269 > 0.0f;
		float fSlow271 = std::max<float>(static_cast<float>(fHslider48), 0.1f);
		float fSlow272 = std::max<float>(fSlow266 / fSlow271, 1.0f);
		float fSlow273 = std::sin(fConst28 * fSlow267);
		float fSlow274 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow269)) * fSlow272 / fSlow273);
		float fSlow275 = fConst28 * (fSlow272 / fSlow273);
		float fSlow276 = ((iSlow270) ? fSlow275 : fSlow274);
		float fSlow277 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow268 * (fSlow276 + fSlow268) + 1.0f));
		int iSlow278 = static_cast<int>(1.0f - static_cast<float>(fCheckbox20));
		int iSlow279 = static_cast<int>(static_cast<float>(fEntry16));
		int iSlow280 = iSlow279 >= 3;
		int iSlow281 = iSlow279 >= 2;
		int iSlow282 = iSlow279 >= 1;
		float fSlow283 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider49), fConst27));
		float fSlow284 = std::max<float>(0.001f, std::min<float>(fSlow283, fConst1));
		float fSlow285 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow284, 1.5676547f)));
		float fSlow286 = static_cast<float>(fHslider50);
		int iSlow287 = fSlow286 > 0.0f;
		float fSlow288 = std::max<float>(static_cast<float>(fHslider51), 0.1f);
		float fSlow289 = std::max<float>(fSlow283 / fSlow288, 1.0f);
		float fSlow290 = std::sin(fConst28 * fSlow284);
		float fSlow291 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow286)) * fSlow289 / fSlow290);
		float fSlow292 = fConst28 * (fSlow289 / fSlow290);
		float fSlow293 = ((iSlow287) ? fSlow292 : fSlow291);
		float fSlow294 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow285 * (fSlow293 + fSlow285) + 1.0f));
		int iSlow295 = static_cast<int>(1.0f - static_cast<float>(fCheckbox21));
		int iSlow296 = static_cast<int>(static_cast<float>(fEntry17));
		int iSlow297 = iSlow296 >= 3;
		int iSlow298 = iSlow296 >= 2;
		int iSlow299 = iSlow296 >= 1;
		float fSlow300 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider52), fConst27));
		float fSlow301 = std::max<float>(0.001f, std::min<float>(fSlow300, fConst1));
		float fSlow302 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow301, 1.5676547f)));
		float fSlow303 = static_cast<float>(fHslider53);
		int iSlow304 = fSlow303 > 0.0f;
		float fSlow305 = std::max<float>(static_cast<float>(fHslider54), 0.1f);
		float fSlow306 = std::max<float>(fSlow300 / fSlow305, 1.0f);
		float fSlow307 = std::sin(fConst28 * fSlow301);
		float fSlow308 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow303)) * fSlow306 / fSlow307);
		float fSlow309 = fConst28 * (fSlow306 / fSlow307);
		float fSlow310 = ((iSlow304) ? fSlow309 : fSlow308);
		float fSlow311 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow302 * (fSlow310 + fSlow302) + 1.0f));
		int iSlow312 = static_cast<int>(1.0f - static_cast<float>(fCheckbox22));
		int iSlow313 = static_cast<int>(static_cast<float>(fEntry18));
		int iSlow314 = iSlow313 >= 3;
		int iSlow315 = iSlow313 >= 2;
		int iSlow316 = iSlow313 >= 1;
		float fSlow317 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider55), fConst27));
		float fSlow318 = std::max<float>(0.001f, std::min<float>(fSlow317, fConst1));
		float fSlow319 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow318, 1.5676547f)));
		float fSlow320 = static_cast<float>(fHslider56);
		int iSlow321 = fSlow320 > 0.0f;
		float fSlow322 = std::max<float>(static_cast<float>(fHslider57), 0.1f);
		float fSlow323 = std::max<float>(fSlow317 / fSlow322, 1.0f);
		float fSlow324 = std::sin(fConst28 * fSlow318);
		float fSlow325 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow320)) * fSlow323 / fSlow324);
		float fSlow326 = fConst28 * (fSlow323 / fSlow324);
		float fSlow327 = ((iSlow321) ? fSlow326 : fSlow325);
		float fSlow328 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow319 * (fSlow327 + fSlow319) + 1.0f));
		int iSlow329 = static_cast<int>(1.0f - static_cast<float>(fCheckbox23));
		int iSlow330 = static_cast<int>(static_cast<float>(fEntry19));
		int iSlow331 = iSlow330 >= 3;
		int iSlow332 = iSlow330 >= 2;
		int iSlow333 = iSlow330 >= 1;
		float fSlow334 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider58), fConst27));
		float fSlow335 = std::max<float>(0.001f, std::min<float>(fSlow334, fConst1));
		float fSlow336 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow335, 1.5676547f)));
		float fSlow337 = static_cast<float>(fHslider59);
		int iSlow338 = fSlow337 > 0.0f;
		float fSlow339 = std::max<float>(static_cast<float>(fHslider60), 0.1f);
		float fSlow340 = std::max<float>(fSlow334 / fSlow339, 1.0f);
		float fSlow341 = std::sin(fConst28 * fSlow335);
		float fSlow342 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow337)) * fSlow340 / fSlow341);
		float fSlow343 = fConst28 * (fSlow340 / fSlow341);
		float fSlow344 = ((iSlow338) ? fSlow343 : fSlow342);
		float fSlow345 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow336 * (fSlow344 + fSlow336) + 1.0f));
		int iSlow346 = static_cast<int>(1.0f - static_cast<float>(fCheckbox24));
		int iSlow347 = static_cast<int>(static_cast<float>(fEntry20));
		int iSlow348 = iSlow347 >= 3;
		int iSlow349 = iSlow347 >= 2;
		int iSlow350 = iSlow347 >= 1;
		float fSlow351 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider61), fConst27));
		float fSlow352 = std::max<float>(0.001f, std::min<float>(fSlow351, fConst1));
		float fSlow353 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow352, 1.5676547f)));
		float fSlow354 = static_cast<float>(fHslider62);
		int iSlow355 = fSlow354 > 0.0f;
		float fSlow356 = std::max<float>(static_cast<float>(fHslider63), 0.1f);
		float fSlow357 = std::max<float>(fSlow351 / fSlow356, 1.0f);
		float fSlow358 = std::sin(fConst28 * fSlow352);
		float fSlow359 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow354)) * fSlow357 / fSlow358);
		float fSlow360 = fConst28 * (fSlow357 / fSlow358);
		float fSlow361 = ((iSlow355) ? fSlow360 : fSlow359);
		float fSlow362 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow353 * (fSlow361 + fSlow353) + 1.0f));
		int iSlow363 = static_cast<int>(1.0f - static_cast<float>(fCheckbox25));
		int iSlow364 = static_cast<int>(static_cast<float>(fEntry21));
		int iSlow365 = iSlow364 >= 3;
		int iSlow366 = iSlow364 >= 2;
		int iSlow367 = iSlow364 >= 1;
		float fSlow368 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider64), fConst27));
		float fSlow369 = std::max<float>(0.001f, std::min<float>(fSlow368, fConst1));
		float fSlow370 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow369, 1.5676547f)));
		float fSlow371 = static_cast<float>(fHslider65);
		int iSlow372 = fSlow371 > 0.0f;
		float fSlow373 = std::max<float>(static_cast<float>(fHslider66), 0.1f);
		float fSlow374 = std::max<float>(fSlow368 / fSlow373, 1.0f);
		float fSlow375 = std::sin(fConst28 * fSlow369);
		float fSlow376 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow371)) * fSlow374 / fSlow375);
		float fSlow377 = fConst28 * (fSlow374 / fSlow375);
		float fSlow378 = ((iSlow372) ? fSlow377 : fSlow376);
		float fSlow379 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow370 * (fSlow378 + fSlow370) + 1.0f));
		int iSlow380 = static_cast<int>(1.0f - static_cast<float>(fCheckbox26));
		int iSlow381 = static_cast<int>(static_cast<float>(fEntry22));
		int iSlow382 = iSlow381 >= 3;
		int iSlow383 = iSlow381 >= 2;
		int iSlow384 = iSlow381 >= 1;
		float fSlow385 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider67), fConst27));
		float fSlow386 = std::max<float>(0.001f, std::min<float>(fSlow385, fConst1));
		float fSlow387 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow386, 1.5676547f)));
		float fSlow388 = static_cast<float>(fHslider68);
		int iSlow389 = fSlow388 > 0.0f;
		float fSlow390 = std::max<float>(static_cast<float>(fHslider69), 0.1f);
		float fSlow391 = std::max<float>(fSlow385 / fSlow390, 1.0f);
		float fSlow392 = std::sin(fConst28 * fSlow386);
		float fSlow393 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow388)) * fSlow391 / fSlow392);
		float fSlow394 = fConst28 * (fSlow391 / fSlow392);
		float fSlow395 = ((iSlow389) ? fSlow394 : fSlow393);
		float fSlow396 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow387 * (fSlow395 + fSlow387) + 1.0f));
		int iSlow397 = static_cast<int>(1.0f - static_cast<float>(fCheckbox27));
		int iSlow398 = static_cast<int>(static_cast<float>(fEntry23));
		int iSlow399 = iSlow398 >= 3;
		int iSlow400 = iSlow398 >= 2;
		int iSlow401 = iSlow398 >= 1;
		float fSlow402 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider70), fConst27));
		float fSlow403 = std::max<float>(0.001f, std::min<float>(fSlow402, fConst1));
		float fSlow404 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow403, 1.5676547f)));
		float fSlow405 = static_cast<float>(fHslider71);
		int iSlow406 = fSlow405 > 0.0f;
		float fSlow407 = std::max<float>(static_cast<float>(fHslider72), 0.1f);
		float fSlow408 = std::max<float>(fSlow402 / fSlow407, 1.0f);
		float fSlow409 = std::sin(fConst28 * fSlow403);
		float fSlow410 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow405)) * fSlow408 / fSlow409);
		float fSlow411 = fConst28 * (fSlow408 / fSlow409);
		float fSlow412 = ((iSlow406) ? fSlow411 : fSlow410);
		float fSlow413 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow404 * (fSlow412 + fSlow404) + 1.0f));
		int iSlow414 = static_cast<int>(1.0f - static_cast<float>(fCheckbox28));
		int iSlow415 = static_cast<int>(static_cast<float>(fEntry24));
		int iSlow416 = iSlow415 >= 3;
		int iSlow417 = iSlow415 >= 2;
		int iSlow418 = iSlow415 >= 1;
		float fSlow419 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider73), fConst27));
		float fSlow420 = std::max<float>(0.001f, std::min<float>(fSlow419, fConst1));
		float fSlow421 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow420, 1.5676547f)));
		float fSlow422 = static_cast<float>(fHslider74);
		int iSlow423 = fSlow422 > 0.0f;
		float fSlow424 = std::max<float>(static_cast<float>(fHslider75), 0.1f);
		float fSlow425 = std::max<float>(fSlow419 / fSlow424, 1.0f);
		float fSlow426 = std::sin(fConst28 * fSlow420);
		float fSlow427 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow422)) * fSlow425 / fSlow426);
		float fSlow428 = fConst28 * (fSlow425 / fSlow426);
		float fSlow429 = ((iSlow423) ? fSlow428 : fSlow427);
		float fSlow430 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow421 * (fSlow429 + fSlow421) + 1.0f));
		int iSlow431 = static_cast<int>(1.0f - static_cast<float>(fCheckbox29));
		int iSlow432 = static_cast<int>(static_cast<float>(fEntry25));
		int iSlow433 = iSlow432 >= 3;
		int iSlow434 = iSlow432 >= 2;
		int iSlow435 = iSlow432 >= 1;
		float fSlow436 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider76), fConst27));
		float fSlow437 = std::max<float>(0.001f, std::min<float>(fSlow436, fConst1));
		float fSlow438 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow437, 1.5676547f)));
		float fSlow439 = static_cast<float>(fHslider77);
		int iSlow440 = fSlow439 > 0.0f;
		float fSlow441 = std::max<float>(static_cast<float>(fHslider78), 0.1f);
		float fSlow442 = std::max<float>(fSlow436 / fSlow441, 1.0f);
		float fSlow443 = std::sin(fConst28 * fSlow437);
		float fSlow444 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow439)) * fSlow442 / fSlow443);
		float fSlow445 = fConst28 * (fSlow442 / fSlow443);
		float fSlow446 = ((iSlow440) ? fSlow445 : fSlow444);
		float fSlow447 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow438 * (fSlow446 + fSlow438) + 1.0f));
		int iSlow448 = static_cast<int>(1.0f - static_cast<float>(fCheckbox30));
		int iSlow449 = static_cast<int>(static_cast<float>(fEntry26));
		int iSlow450 = iSlow449 >= 3;
		int iSlow451 = iSlow449 >= 2;
		int iSlow452 = iSlow449 >= 1;
		float fSlow453 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider79), fConst27));
		float fSlow454 = std::max<float>(0.001f, std::min<float>(fSlow453, fConst1));
		float fSlow455 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow454, 1.5676547f)));
		float fSlow456 = static_cast<float>(fHslider80);
		int iSlow457 = fSlow456 > 0.0f;
		float fSlow458 = std::max<float>(static_cast<float>(fHslider81), 0.1f);
		float fSlow459 = std::max<float>(fSlow453 / fSlow458, 1.0f);
		float fSlow460 = std::sin(fConst28 * fSlow454);
		float fSlow461 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow456)) * fSlow459 / fSlow460);
		float fSlow462 = fConst28 * (fSlow459 / fSlow460);
		float fSlow463 = ((iSlow457) ? fSlow462 : fSlow461);
		float fSlow464 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow455 * (fSlow463 + fSlow455) + 1.0f));
		int iSlow465 = static_cast<int>(1.0f - static_cast<float>(fCheckbox31));
		int iSlow466 = static_cast<int>(static_cast<float>(fEntry27));
		int iSlow467 = iSlow466 >= 3;
		int iSlow468 = iSlow466 >= 2;
		int iSlow469 = iSlow466 >= 1;
		float fSlow470 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider82), fConst27));
		float fSlow471 = std::max<float>(0.001f, std::min<float>(fSlow470, fConst1));
		float fSlow472 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow471, 1.5676547f)));
		float fSlow473 = static_cast<float>(fHslider83);
		int iSlow474 = fSlow473 > 0.0f;
		float fSlow475 = std::max<float>(static_cast<float>(fHslider84), 0.1f);
		float fSlow476 = std::max<float>(fSlow470 / fSlow475, 1.0f);
		float fSlow477 = std::sin(fConst28 * fSlow471);
		float fSlow478 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow473)) * fSlow476 / fSlow477);
		float fSlow479 = fConst28 * (fSlow476 / fSlow477);
		float fSlow480 = ((iSlow474) ? fSlow479 : fSlow478);
		float fSlow481 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow472 * (fSlow480 + fSlow472) + 1.0f));
		int iSlow482 = static_cast<int>(1.0f - static_cast<float>(fCheckbox32));
		int iSlow483 = static_cast<int>(static_cast<float>(fEntry28));
		int iSlow484 = iSlow483 >= 3;
		int iSlow485 = iSlow483 >= 2;
		int iSlow486 = iSlow483 >= 1;
		float fSlow487 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider85), fConst27));
		float fSlow488 = std::max<float>(0.001f, std::min<float>(fSlow487, fConst1));
		float fSlow489 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow488, 1.5676547f)));
		float fSlow490 = static_cast<float>(fHslider86);
		int iSlow491 = fSlow490 > 0.0f;
		float fSlow492 = std::max<float>(static_cast<float>(fHslider87), 0.1f);
		float fSlow493 = std::max<float>(fSlow487 / fSlow492, 1.0f);
		float fSlow494 = std::sin(fConst28 * fSlow488);
		float fSlow495 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow490)) * fSlow493 / fSlow494);
		float fSlow496 = fConst28 * (fSlow493 / fSlow494);
		float fSlow497 = ((iSlow491) ? fSlow496 : fSlow495);
		float fSlow498 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow489 * (fSlow497 + fSlow489) + 1.0f));
		int iSlow499 = static_cast<int>(1.0f - static_cast<float>(fCheckbox33));
		int iSlow500 = static_cast<int>(static_cast<float>(fEntry29));
		int iSlow501 = iSlow500 >= 3;
		int iSlow502 = iSlow500 >= 2;
		int iSlow503 = iSlow500 >= 1;
		float fSlow504 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider88), fConst27));
		float fSlow505 = std::max<float>(0.001f, std::min<float>(fSlow504, fConst1));
		float fSlow506 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow505, 1.5676547f)));
		float fSlow507 = static_cast<float>(fHslider89);
		int iSlow508 = fSlow507 > 0.0f;
		float fSlow509 = std::max<float>(static_cast<float>(fHslider90), 0.1f);
		float fSlow510 = std::max<float>(fSlow504 / fSlow509, 1.0f);
		float fSlow511 = std::sin(fConst28 * fSlow505);
		float fSlow512 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow507)) * fSlow510 / fSlow511);
		float fSlow513 = fConst28 * (fSlow510 / fSlow511);
		float fSlow514 = ((iSlow508) ? fSlow513 : fSlow512);
		float fSlow515 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow506 * (fSlow514 + fSlow506) + 1.0f));
		int iSlow516 = static_cast<int>(1.0f - static_cast<float>(fCheckbox34));
		int iSlow517 = static_cast<int>(static_cast<float>(fEntry30));
		int iSlow518 = iSlow517 >= 3;
		int iSlow519 = iSlow517 >= 2;
		int iSlow520 = iSlow517 >= 1;
		float fSlow521 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider91), fConst27));
		float fSlow522 = std::max<float>(0.001f, std::min<float>(fSlow521, fConst1));
		float fSlow523 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow522, 1.5676547f)));
		float fSlow524 = static_cast<float>(fHslider92);
		int iSlow525 = fSlow524 > 0.0f;
		float fSlow526 = std::max<float>(static_cast<float>(fHslider93), 0.1f);
		float fSlow527 = std::max<float>(fSlow521 / fSlow526, 1.0f);
		float fSlow528 = std::sin(fConst28 * fSlow522);
		float fSlow529 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow524)) * fSlow527 / fSlow528);
		float fSlow530 = fConst28 * (fSlow527 / fSlow528);
		float fSlow531 = ((iSlow525) ? fSlow530 : fSlow529);
		float fSlow532 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow523 * (fSlow531 + fSlow523) + 1.0f));
		int iSlow533 = static_cast<int>(1.0f - static_cast<float>(fCheckbox35));
		int iSlow534 = static_cast<int>(static_cast<float>(fEntry31));
		int iSlow535 = iSlow534 >= 3;
		int iSlow536 = iSlow534 >= 2;
		int iSlow537 = iSlow534 >= 1;
		float fSlow538 = std::max<float>(2e+01f, std::min<float>(static_cast<float>(fHslider94), fConst27));
		float fSlow539 = std::max<float>(0.001f, std::min<float>(fSlow538, fConst1));
		float fSlow540 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow539, 1.5676547f)));
		float fSlow541 = static_cast<float>(fHslider95);
		int iSlow542 = fSlow541 > 0.0f;
		float fSlow543 = std::max<float>(static_cast<float>(fHslider96), 0.1f);
		float fSlow544 = std::max<float>(fSlow538 / fSlow543, 1.0f);
		float fSlow545 = std::sin(fConst28 * fSlow539);
		float fSlow546 = fConst28 * (std::pow(1e+01f, 0.05f * std::fabs(fSlow541)) * fSlow544 / fSlow545);
		float fSlow547 = fConst28 * (fSlow544 / fSlow545);
		float fSlow548 = ((iSlow542) ? fSlow547 : fSlow546);
		float fSlow549 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow540 * (fSlow548 + fSlow540) + 1.0f));
		float fSlow550 = std::pow(1e+01f, 0.05f * static_cast<float>(fHslider97));
		float fSlow551 = 0.5f * fSlow550;
		float fSlow552 = static_cast<float>(fHslider98);
		float fSlow553 = std::max<float>(std::fabs(fSlow548), 1.0f);
		float fSlow554 = 1.0f / fSlow553;
		float fSlow555 = fSlow553 * fSlow540;
		float fSlow556 = fSlow555 * fSlow549;
		float fSlow557 = ((iSlow542) ? fSlow546 : fSlow547);
		float fSlow558 = std::pow(1e+01f, 0.025f * fSlow541);
		float fSlow559 = (fSlow558 + -1.0f) / fSlow543;
		float fSlow560 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow538, 1.5676547f)));
		float fSlow561 = 1.0f / fSlow543;
		float fSlow562 = std::sqrt(fSlow558);
		float fSlow563 = fSlow560 / fSlow562;
		float fSlow564 = fSlow561 + fSlow563;
		float fSlow565 = fSlow560 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow560 * fSlow564 / fSlow562 + 1.0f)) / fSlow562;
		float fSlow566 = 2.0f * fSlow565;
		float fSlow567 = 2.0f * fSlow563;
		float fSlow568 = NothingFaustDsp_faustpower2_f(fSlow558);
		float fSlow569 = fSlow568 + -1.0f;
		float fSlow570 = 0.5f * fSlow550 * fSlow558;
		float fSlow571 = (1.0f - fSlow558) / fSlow543;
		float fSlow572 = fSlow560 * fSlow562;
		float fSlow573 = fSlow561 + fSlow572;
		float fSlow574 = fSlow572 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow572 * fSlow573 + 1.0f));
		float fSlow575 = 2.0f * fSlow574;
		float fSlow576 = 2.0f * fSlow572;
		float fSlow577 = 1.0f - fSlow568;
		int iSlow578 = iSlow534 >= 5;
		int iSlow579 = iSlow534 >= 4;
		float fSlow580 = std::max<float>(std::fabs(fSlow561), 1.0f);
		float fSlow581 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow580);
		float fSlow582 = fSlow580 * fSlow560;
		float fSlow583 = fSlow561 + fSlow560;
		float fSlow584 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow560 * fSlow583 + 1.0f));
		float fSlow585 = fSlow582 * fSlow584;
		float fSlow586 = 1.0f / fSlow580;
		float fSlow587 = fSlow560 * fSlow584;
		float fSlow588 = 2.0f * fSlow587;
		float fSlow589 = 2.0f * fSlow560;
		float fSlow590 = std::max<float>(std::fabs(fSlow531), 1.0f);
		float fSlow591 = 1.0f / fSlow590;
		float fSlow592 = fSlow590 * fSlow523;
		float fSlow593 = fSlow592 * fSlow532;
		float fSlow594 = ((iSlow525) ? fSlow529 : fSlow530);
		float fSlow595 = std::pow(1e+01f, 0.025f * fSlow524);
		float fSlow596 = (fSlow595 + -1.0f) / fSlow526;
		float fSlow597 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow521, 1.5676547f)));
		float fSlow598 = 1.0f / fSlow526;
		float fSlow599 = std::sqrt(fSlow595);
		float fSlow600 = fSlow597 / fSlow599;
		float fSlow601 = fSlow598 + fSlow600;
		float fSlow602 = fSlow597 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow597 * fSlow601 / fSlow599 + 1.0f)) / fSlow599;
		float fSlow603 = 2.0f * fSlow602;
		float fSlow604 = 2.0f * fSlow600;
		float fSlow605 = NothingFaustDsp_faustpower2_f(fSlow595);
		float fSlow606 = fSlow605 + -1.0f;
		float fSlow607 = (1.0f - fSlow595) / fSlow526;
		float fSlow608 = fSlow597 * fSlow599;
		float fSlow609 = fSlow598 + fSlow608;
		float fSlow610 = fSlow608 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow608 * fSlow609 + 1.0f));
		float fSlow611 = 2.0f * fSlow610;
		float fSlow612 = 2.0f * fSlow608;
		float fSlow613 = 1.0f - fSlow605;
		int iSlow614 = iSlow517 >= 5;
		int iSlow615 = iSlow517 >= 4;
		float fSlow616 = std::max<float>(std::fabs(fSlow598), 1.0f);
		float fSlow617 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow616);
		float fSlow618 = fSlow616 * fSlow597;
		float fSlow619 = fSlow598 + fSlow597;
		float fSlow620 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow597 * fSlow619 + 1.0f));
		float fSlow621 = fSlow618 * fSlow620;
		float fSlow622 = 1.0f / fSlow616;
		float fSlow623 = fSlow597 * fSlow620;
		float fSlow624 = 2.0f * fSlow623;
		float fSlow625 = 2.0f * fSlow597;
		float fSlow626 = std::max<float>(std::fabs(fSlow514), 1.0f);
		float fSlow627 = 1.0f / fSlow626;
		float fSlow628 = fSlow626 * fSlow506;
		float fSlow629 = fSlow628 * fSlow515;
		float fSlow630 = ((iSlow508) ? fSlow512 : fSlow513);
		float fSlow631 = std::pow(1e+01f, 0.025f * fSlow507);
		float fSlow632 = (fSlow631 + -1.0f) / fSlow509;
		float fSlow633 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow504, 1.5676547f)));
		float fSlow634 = 1.0f / fSlow509;
		float fSlow635 = std::sqrt(fSlow631);
		float fSlow636 = fSlow633 / fSlow635;
		float fSlow637 = fSlow634 + fSlow636;
		float fSlow638 = fSlow633 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow633 * fSlow637 / fSlow635 + 1.0f)) / fSlow635;
		float fSlow639 = 2.0f * fSlow638;
		float fSlow640 = 2.0f * fSlow636;
		float fSlow641 = NothingFaustDsp_faustpower2_f(fSlow631);
		float fSlow642 = fSlow641 + -1.0f;
		float fSlow643 = (1.0f - fSlow631) / fSlow509;
		float fSlow644 = fSlow633 * fSlow635;
		float fSlow645 = fSlow634 + fSlow644;
		float fSlow646 = fSlow644 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow644 * fSlow645 + 1.0f));
		float fSlow647 = 2.0f * fSlow646;
		float fSlow648 = 2.0f * fSlow644;
		float fSlow649 = 1.0f - fSlow641;
		int iSlow650 = iSlow500 >= 5;
		int iSlow651 = iSlow500 >= 4;
		float fSlow652 = std::max<float>(std::fabs(fSlow634), 1.0f);
		float fSlow653 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow652);
		float fSlow654 = fSlow652 * fSlow633;
		float fSlow655 = fSlow634 + fSlow633;
		float fSlow656 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow633 * fSlow655 + 1.0f));
		float fSlow657 = fSlow654 * fSlow656;
		float fSlow658 = 1.0f / fSlow652;
		float fSlow659 = fSlow633 * fSlow656;
		float fSlow660 = 2.0f * fSlow659;
		float fSlow661 = 2.0f * fSlow633;
		float fSlow662 = std::max<float>(std::fabs(fSlow497), 1.0f);
		float fSlow663 = 1.0f / fSlow662;
		float fSlow664 = fSlow662 * fSlow489;
		float fSlow665 = fSlow664 * fSlow498;
		float fSlow666 = ((iSlow491) ? fSlow495 : fSlow496);
		float fSlow667 = std::pow(1e+01f, 0.025f * fSlow490);
		float fSlow668 = (fSlow667 + -1.0f) / fSlow492;
		float fSlow669 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow487, 1.5676547f)));
		float fSlow670 = 1.0f / fSlow492;
		float fSlow671 = std::sqrt(fSlow667);
		float fSlow672 = fSlow669 / fSlow671;
		float fSlow673 = fSlow670 + fSlow672;
		float fSlow674 = fSlow669 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow669 * fSlow673 / fSlow671 + 1.0f)) / fSlow671;
		float fSlow675 = 2.0f * fSlow674;
		float fSlow676 = 2.0f * fSlow672;
		float fSlow677 = NothingFaustDsp_faustpower2_f(fSlow667);
		float fSlow678 = fSlow677 + -1.0f;
		float fSlow679 = (1.0f - fSlow667) / fSlow492;
		float fSlow680 = fSlow669 * fSlow671;
		float fSlow681 = fSlow670 + fSlow680;
		float fSlow682 = fSlow680 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow680 * fSlow681 + 1.0f));
		float fSlow683 = 2.0f * fSlow682;
		float fSlow684 = 2.0f * fSlow680;
		float fSlow685 = 1.0f - fSlow677;
		int iSlow686 = iSlow483 >= 5;
		int iSlow687 = iSlow483 >= 4;
		float fSlow688 = std::max<float>(std::fabs(fSlow670), 1.0f);
		float fSlow689 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow688);
		float fSlow690 = fSlow688 * fSlow669;
		float fSlow691 = fSlow670 + fSlow669;
		float fSlow692 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow669 * fSlow691 + 1.0f));
		float fSlow693 = fSlow690 * fSlow692;
		float fSlow694 = 1.0f / fSlow688;
		float fSlow695 = fSlow669 * fSlow692;
		float fSlow696 = 2.0f * fSlow695;
		float fSlow697 = 2.0f * fSlow669;
		float fSlow698 = std::max<float>(std::fabs(fSlow480), 1.0f);
		float fSlow699 = 1.0f / fSlow698;
		float fSlow700 = fSlow698 * fSlow472;
		float fSlow701 = fSlow700 * fSlow481;
		float fSlow702 = ((iSlow474) ? fSlow478 : fSlow479);
		float fSlow703 = std::pow(1e+01f, 0.025f * fSlow473);
		float fSlow704 = (fSlow703 + -1.0f) / fSlow475;
		float fSlow705 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow470, 1.5676547f)));
		float fSlow706 = 1.0f / fSlow475;
		float fSlow707 = std::sqrt(fSlow703);
		float fSlow708 = fSlow705 / fSlow707;
		float fSlow709 = fSlow706 + fSlow708;
		float fSlow710 = fSlow705 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow705 * fSlow709 / fSlow707 + 1.0f)) / fSlow707;
		float fSlow711 = 2.0f * fSlow710;
		float fSlow712 = 2.0f * fSlow708;
		float fSlow713 = NothingFaustDsp_faustpower2_f(fSlow703);
		float fSlow714 = fSlow713 + -1.0f;
		float fSlow715 = (1.0f - fSlow703) / fSlow475;
		float fSlow716 = fSlow705 * fSlow707;
		float fSlow717 = fSlow706 + fSlow716;
		float fSlow718 = fSlow716 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow716 * fSlow717 + 1.0f));
		float fSlow719 = 2.0f * fSlow718;
		float fSlow720 = 2.0f * fSlow716;
		float fSlow721 = 1.0f - fSlow713;
		int iSlow722 = iSlow466 >= 5;
		int iSlow723 = iSlow466 >= 4;
		float fSlow724 = std::max<float>(std::fabs(fSlow706), 1.0f);
		float fSlow725 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow724);
		float fSlow726 = fSlow724 * fSlow705;
		float fSlow727 = fSlow706 + fSlow705;
		float fSlow728 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow705 * fSlow727 + 1.0f));
		float fSlow729 = fSlow726 * fSlow728;
		float fSlow730 = 1.0f / fSlow724;
		float fSlow731 = fSlow705 * fSlow728;
		float fSlow732 = 2.0f * fSlow731;
		float fSlow733 = 2.0f * fSlow705;
		float fSlow734 = std::max<float>(std::fabs(fSlow463), 1.0f);
		float fSlow735 = 1.0f / fSlow734;
		float fSlow736 = fSlow734 * fSlow455;
		float fSlow737 = fSlow736 * fSlow464;
		float fSlow738 = ((iSlow457) ? fSlow461 : fSlow462);
		float fSlow739 = std::pow(1e+01f, 0.025f * fSlow456);
		float fSlow740 = (fSlow739 + -1.0f) / fSlow458;
		float fSlow741 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow453, 1.5676547f)));
		float fSlow742 = 1.0f / fSlow458;
		float fSlow743 = std::sqrt(fSlow739);
		float fSlow744 = fSlow741 / fSlow743;
		float fSlow745 = fSlow742 + fSlow744;
		float fSlow746 = fSlow741 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow741 * fSlow745 / fSlow743 + 1.0f)) / fSlow743;
		float fSlow747 = 2.0f * fSlow746;
		float fSlow748 = 2.0f * fSlow744;
		float fSlow749 = NothingFaustDsp_faustpower2_f(fSlow739);
		float fSlow750 = fSlow749 + -1.0f;
		float fSlow751 = (1.0f - fSlow739) / fSlow458;
		float fSlow752 = fSlow741 * fSlow743;
		float fSlow753 = fSlow742 + fSlow752;
		float fSlow754 = fSlow752 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow752 * fSlow753 + 1.0f));
		float fSlow755 = 2.0f * fSlow754;
		float fSlow756 = 2.0f * fSlow752;
		float fSlow757 = 1.0f - fSlow749;
		int iSlow758 = iSlow449 >= 5;
		int iSlow759 = iSlow449 >= 4;
		float fSlow760 = std::max<float>(std::fabs(fSlow742), 1.0f);
		float fSlow761 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow760);
		float fSlow762 = fSlow760 * fSlow741;
		float fSlow763 = fSlow742 + fSlow741;
		float fSlow764 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow741 * fSlow763 + 1.0f));
		float fSlow765 = fSlow762 * fSlow764;
		float fSlow766 = 1.0f / fSlow760;
		float fSlow767 = fSlow741 * fSlow764;
		float fSlow768 = 2.0f * fSlow767;
		float fSlow769 = 2.0f * fSlow741;
		float fSlow770 = std::max<float>(std::fabs(fSlow446), 1.0f);
		float fSlow771 = 1.0f / fSlow770;
		float fSlow772 = fSlow770 * fSlow438;
		float fSlow773 = fSlow772 * fSlow447;
		float fSlow774 = ((iSlow440) ? fSlow444 : fSlow445);
		float fSlow775 = std::pow(1e+01f, 0.025f * fSlow439);
		float fSlow776 = (fSlow775 + -1.0f) / fSlow441;
		float fSlow777 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow436, 1.5676547f)));
		float fSlow778 = 1.0f / fSlow441;
		float fSlow779 = std::sqrt(fSlow775);
		float fSlow780 = fSlow777 / fSlow779;
		float fSlow781 = fSlow778 + fSlow780;
		float fSlow782 = fSlow777 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow777 * fSlow781 / fSlow779 + 1.0f)) / fSlow779;
		float fSlow783 = 2.0f * fSlow782;
		float fSlow784 = 2.0f * fSlow780;
		float fSlow785 = NothingFaustDsp_faustpower2_f(fSlow775);
		float fSlow786 = fSlow785 + -1.0f;
		float fSlow787 = (1.0f - fSlow775) / fSlow441;
		float fSlow788 = fSlow777 * fSlow779;
		float fSlow789 = fSlow778 + fSlow788;
		float fSlow790 = fSlow788 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow788 * fSlow789 + 1.0f));
		float fSlow791 = 2.0f * fSlow790;
		float fSlow792 = 2.0f * fSlow788;
		float fSlow793 = 1.0f - fSlow785;
		int iSlow794 = iSlow432 >= 5;
		int iSlow795 = iSlow432 >= 4;
		float fSlow796 = std::max<float>(std::fabs(fSlow778), 1.0f);
		float fSlow797 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow796);
		float fSlow798 = fSlow796 * fSlow777;
		float fSlow799 = fSlow778 + fSlow777;
		float fSlow800 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow777 * fSlow799 + 1.0f));
		float fSlow801 = fSlow798 * fSlow800;
		float fSlow802 = 1.0f / fSlow796;
		float fSlow803 = fSlow777 * fSlow800;
		float fSlow804 = 2.0f * fSlow803;
		float fSlow805 = 2.0f * fSlow777;
		float fSlow806 = std::max<float>(std::fabs(fSlow429), 1.0f);
		float fSlow807 = 1.0f / fSlow806;
		float fSlow808 = fSlow806 * fSlow421;
		float fSlow809 = fSlow808 * fSlow430;
		float fSlow810 = ((iSlow423) ? fSlow427 : fSlow428);
		float fSlow811 = std::pow(1e+01f, 0.025f * fSlow422);
		float fSlow812 = (fSlow811 + -1.0f) / fSlow424;
		float fSlow813 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow419, 1.5676547f)));
		float fSlow814 = 1.0f / fSlow424;
		float fSlow815 = std::sqrt(fSlow811);
		float fSlow816 = fSlow813 / fSlow815;
		float fSlow817 = fSlow814 + fSlow816;
		float fSlow818 = fSlow813 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow813 * fSlow817 / fSlow815 + 1.0f)) / fSlow815;
		float fSlow819 = 2.0f * fSlow818;
		float fSlow820 = 2.0f * fSlow816;
		float fSlow821 = NothingFaustDsp_faustpower2_f(fSlow811);
		float fSlow822 = fSlow821 + -1.0f;
		float fSlow823 = (1.0f - fSlow811) / fSlow424;
		float fSlow824 = fSlow813 * fSlow815;
		float fSlow825 = fSlow814 + fSlow824;
		float fSlow826 = fSlow824 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow824 * fSlow825 + 1.0f));
		float fSlow827 = 2.0f * fSlow826;
		float fSlow828 = 2.0f * fSlow824;
		float fSlow829 = 1.0f - fSlow821;
		int iSlow830 = iSlow415 >= 5;
		int iSlow831 = iSlow415 >= 4;
		float fSlow832 = std::max<float>(std::fabs(fSlow814), 1.0f);
		float fSlow833 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow832);
		float fSlow834 = fSlow832 * fSlow813;
		float fSlow835 = fSlow814 + fSlow813;
		float fSlow836 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow813 * fSlow835 + 1.0f));
		float fSlow837 = fSlow834 * fSlow836;
		float fSlow838 = 1.0f / fSlow832;
		float fSlow839 = fSlow813 * fSlow836;
		float fSlow840 = 2.0f * fSlow839;
		float fSlow841 = 2.0f * fSlow813;
		float fSlow842 = std::max<float>(std::fabs(fSlow412), 1.0f);
		float fSlow843 = 1.0f / fSlow842;
		float fSlow844 = fSlow842 * fSlow404;
		float fSlow845 = fSlow844 * fSlow413;
		float fSlow846 = ((iSlow406) ? fSlow410 : fSlow411);
		float fSlow847 = std::pow(1e+01f, 0.025f * fSlow405);
		float fSlow848 = (fSlow847 + -1.0f) / fSlow407;
		float fSlow849 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow402, 1.5676547f)));
		float fSlow850 = 1.0f / fSlow407;
		float fSlow851 = std::sqrt(fSlow847);
		float fSlow852 = fSlow849 / fSlow851;
		float fSlow853 = fSlow850 + fSlow852;
		float fSlow854 = fSlow849 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow849 * fSlow853 / fSlow851 + 1.0f)) / fSlow851;
		float fSlow855 = 2.0f * fSlow854;
		float fSlow856 = 2.0f * fSlow852;
		float fSlow857 = NothingFaustDsp_faustpower2_f(fSlow847);
		float fSlow858 = fSlow857 + -1.0f;
		float fSlow859 = (1.0f - fSlow847) / fSlow407;
		float fSlow860 = fSlow849 * fSlow851;
		float fSlow861 = fSlow850 + fSlow860;
		float fSlow862 = fSlow860 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow860 * fSlow861 + 1.0f));
		float fSlow863 = 2.0f * fSlow862;
		float fSlow864 = 2.0f * fSlow860;
		float fSlow865 = 1.0f - fSlow857;
		int iSlow866 = iSlow398 >= 5;
		int iSlow867 = iSlow398 >= 4;
		float fSlow868 = std::max<float>(std::fabs(fSlow850), 1.0f);
		float fSlow869 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow868);
		float fSlow870 = fSlow868 * fSlow849;
		float fSlow871 = fSlow850 + fSlow849;
		float fSlow872 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow849 * fSlow871 + 1.0f));
		float fSlow873 = fSlow870 * fSlow872;
		float fSlow874 = 1.0f / fSlow868;
		float fSlow875 = fSlow849 * fSlow872;
		float fSlow876 = 2.0f * fSlow875;
		float fSlow877 = 2.0f * fSlow849;
		float fSlow878 = std::max<float>(std::fabs(fSlow395), 1.0f);
		float fSlow879 = 1.0f / fSlow878;
		float fSlow880 = fSlow878 * fSlow387;
		float fSlow881 = fSlow880 * fSlow396;
		float fSlow882 = ((iSlow389) ? fSlow393 : fSlow394);
		float fSlow883 = std::pow(1e+01f, 0.025f * fSlow388);
		float fSlow884 = (fSlow883 + -1.0f) / fSlow390;
		float fSlow885 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow385, 1.5676547f)));
		float fSlow886 = 1.0f / fSlow390;
		float fSlow887 = std::sqrt(fSlow883);
		float fSlow888 = fSlow885 / fSlow887;
		float fSlow889 = fSlow886 + fSlow888;
		float fSlow890 = fSlow885 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow885 * fSlow889 / fSlow887 + 1.0f)) / fSlow887;
		float fSlow891 = 2.0f * fSlow890;
		float fSlow892 = 2.0f * fSlow888;
		float fSlow893 = NothingFaustDsp_faustpower2_f(fSlow883);
		float fSlow894 = fSlow893 + -1.0f;
		float fSlow895 = (1.0f - fSlow883) / fSlow390;
		float fSlow896 = fSlow885 * fSlow887;
		float fSlow897 = fSlow886 + fSlow896;
		float fSlow898 = fSlow896 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow896 * fSlow897 + 1.0f));
		float fSlow899 = 2.0f * fSlow898;
		float fSlow900 = 2.0f * fSlow896;
		float fSlow901 = 1.0f - fSlow893;
		int iSlow902 = iSlow381 >= 5;
		int iSlow903 = iSlow381 >= 4;
		float fSlow904 = std::max<float>(std::fabs(fSlow886), 1.0f);
		float fSlow905 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow904);
		float fSlow906 = fSlow904 * fSlow885;
		float fSlow907 = fSlow886 + fSlow885;
		float fSlow908 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow885 * fSlow907 + 1.0f));
		float fSlow909 = fSlow906 * fSlow908;
		float fSlow910 = 1.0f / fSlow904;
		float fSlow911 = fSlow885 * fSlow908;
		float fSlow912 = 2.0f * fSlow911;
		float fSlow913 = 2.0f * fSlow885;
		float fSlow914 = std::max<float>(std::fabs(fSlow378), 1.0f);
		float fSlow915 = 1.0f / fSlow914;
		float fSlow916 = fSlow914 * fSlow370;
		float fSlow917 = fSlow916 * fSlow379;
		float fSlow918 = ((iSlow372) ? fSlow376 : fSlow377);
		float fSlow919 = std::pow(1e+01f, 0.025f * fSlow371);
		float fSlow920 = (fSlow919 + -1.0f) / fSlow373;
		float fSlow921 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow368, 1.5676547f)));
		float fSlow922 = 1.0f / fSlow373;
		float fSlow923 = std::sqrt(fSlow919);
		float fSlow924 = fSlow921 / fSlow923;
		float fSlow925 = fSlow922 + fSlow924;
		float fSlow926 = fSlow921 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow921 * fSlow925 / fSlow923 + 1.0f)) / fSlow923;
		float fSlow927 = 2.0f * fSlow926;
		float fSlow928 = 2.0f * fSlow924;
		float fSlow929 = NothingFaustDsp_faustpower2_f(fSlow919);
		float fSlow930 = fSlow929 + -1.0f;
		float fSlow931 = (1.0f - fSlow919) / fSlow373;
		float fSlow932 = fSlow921 * fSlow923;
		float fSlow933 = fSlow922 + fSlow932;
		float fSlow934 = fSlow932 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow932 * fSlow933 + 1.0f));
		float fSlow935 = 2.0f * fSlow934;
		float fSlow936 = 2.0f * fSlow932;
		float fSlow937 = 1.0f - fSlow929;
		int iSlow938 = iSlow364 >= 5;
		int iSlow939 = iSlow364 >= 4;
		float fSlow940 = std::max<float>(std::fabs(fSlow922), 1.0f);
		float fSlow941 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow940);
		float fSlow942 = fSlow940 * fSlow921;
		float fSlow943 = fSlow922 + fSlow921;
		float fSlow944 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow921 * fSlow943 + 1.0f));
		float fSlow945 = fSlow942 * fSlow944;
		float fSlow946 = 1.0f / fSlow940;
		float fSlow947 = fSlow921 * fSlow944;
		float fSlow948 = 2.0f * fSlow947;
		float fSlow949 = 2.0f * fSlow921;
		float fSlow950 = std::max<float>(std::fabs(fSlow361), 1.0f);
		float fSlow951 = 1.0f / fSlow950;
		float fSlow952 = fSlow950 * fSlow353;
		float fSlow953 = fSlow952 * fSlow362;
		float fSlow954 = ((iSlow355) ? fSlow359 : fSlow360);
		float fSlow955 = std::pow(1e+01f, 0.025f * fSlow354);
		float fSlow956 = (fSlow955 + -1.0f) / fSlow356;
		float fSlow957 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow351, 1.5676547f)));
		float fSlow958 = 1.0f / fSlow356;
		float fSlow959 = std::sqrt(fSlow955);
		float fSlow960 = fSlow957 / fSlow959;
		float fSlow961 = fSlow958 + fSlow960;
		float fSlow962 = fSlow957 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow957 * fSlow961 / fSlow959 + 1.0f)) / fSlow959;
		float fSlow963 = 2.0f * fSlow962;
		float fSlow964 = 2.0f * fSlow960;
		float fSlow965 = NothingFaustDsp_faustpower2_f(fSlow955);
		float fSlow966 = fSlow965 + -1.0f;
		float fSlow967 = (1.0f - fSlow955) / fSlow356;
		float fSlow968 = fSlow957 * fSlow959;
		float fSlow969 = fSlow958 + fSlow968;
		float fSlow970 = fSlow968 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow968 * fSlow969 + 1.0f));
		float fSlow971 = 2.0f * fSlow970;
		float fSlow972 = 2.0f * fSlow968;
		float fSlow973 = 1.0f - fSlow965;
		int iSlow974 = iSlow347 >= 5;
		int iSlow975 = iSlow347 >= 4;
		float fSlow976 = std::max<float>(std::fabs(fSlow958), 1.0f);
		float fSlow977 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow976);
		float fSlow978 = fSlow976 * fSlow957;
		float fSlow979 = fSlow958 + fSlow957;
		float fSlow980 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow957 * fSlow979 + 1.0f));
		float fSlow981 = fSlow978 * fSlow980;
		float fSlow982 = 1.0f / fSlow976;
		float fSlow983 = fSlow957 * fSlow980;
		float fSlow984 = 2.0f * fSlow983;
		float fSlow985 = 2.0f * fSlow957;
		float fSlow986 = std::max<float>(std::fabs(fSlow344), 1.0f);
		float fSlow987 = 1.0f / fSlow986;
		float fSlow988 = fSlow986 * fSlow336;
		float fSlow989 = fSlow988 * fSlow345;
		float fSlow990 = ((iSlow338) ? fSlow342 : fSlow343);
		float fSlow991 = std::pow(1e+01f, 0.025f * fSlow337);
		float fSlow992 = (fSlow991 + -1.0f) / fSlow339;
		float fSlow993 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow334, 1.5676547f)));
		float fSlow994 = 1.0f / fSlow339;
		float fSlow995 = std::sqrt(fSlow991);
		float fSlow996 = fSlow993 / fSlow995;
		float fSlow997 = fSlow994 + fSlow996;
		float fSlow998 = fSlow993 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow993 * fSlow997 / fSlow995 + 1.0f)) / fSlow995;
		float fSlow999 = 2.0f * fSlow998;
		float fSlow1000 = 2.0f * fSlow996;
		float fSlow1001 = NothingFaustDsp_faustpower2_f(fSlow991);
		float fSlow1002 = fSlow1001 + -1.0f;
		float fSlow1003 = (1.0f - fSlow991) / fSlow339;
		float fSlow1004 = fSlow993 * fSlow995;
		float fSlow1005 = fSlow994 + fSlow1004;
		float fSlow1006 = fSlow1004 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1004 * fSlow1005 + 1.0f));
		float fSlow1007 = 2.0f * fSlow1006;
		float fSlow1008 = 2.0f * fSlow1004;
		float fSlow1009 = 1.0f - fSlow1001;
		int iSlow1010 = iSlow330 >= 5;
		int iSlow1011 = iSlow330 >= 4;
		float fSlow1012 = std::max<float>(std::fabs(fSlow994), 1.0f);
		float fSlow1013 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1012);
		float fSlow1014 = fSlow1012 * fSlow993;
		float fSlow1015 = fSlow994 + fSlow993;
		float fSlow1016 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow993 * fSlow1015 + 1.0f));
		float fSlow1017 = fSlow1014 * fSlow1016;
		float fSlow1018 = 1.0f / fSlow1012;
		float fSlow1019 = fSlow993 * fSlow1016;
		float fSlow1020 = 2.0f * fSlow1019;
		float fSlow1021 = 2.0f * fSlow993;
		float fSlow1022 = std::max<float>(std::fabs(fSlow327), 1.0f);
		float fSlow1023 = 1.0f / fSlow1022;
		float fSlow1024 = fSlow1022 * fSlow319;
		float fSlow1025 = fSlow1024 * fSlow328;
		float fSlow1026 = ((iSlow321) ? fSlow325 : fSlow326);
		float fSlow1027 = std::pow(1e+01f, 0.025f * fSlow320);
		float fSlow1028 = (fSlow1027 + -1.0f) / fSlow322;
		float fSlow1029 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow317, 1.5676547f)));
		float fSlow1030 = 1.0f / fSlow322;
		float fSlow1031 = std::sqrt(fSlow1027);
		float fSlow1032 = fSlow1029 / fSlow1031;
		float fSlow1033 = fSlow1030 + fSlow1032;
		float fSlow1034 = fSlow1029 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1029 * fSlow1033 / fSlow1031 + 1.0f)) / fSlow1031;
		float fSlow1035 = 2.0f * fSlow1034;
		float fSlow1036 = 2.0f * fSlow1032;
		float fSlow1037 = NothingFaustDsp_faustpower2_f(fSlow1027);
		float fSlow1038 = fSlow1037 + -1.0f;
		float fSlow1039 = (1.0f - fSlow1027) / fSlow322;
		float fSlow1040 = fSlow1029 * fSlow1031;
		float fSlow1041 = fSlow1030 + fSlow1040;
		float fSlow1042 = fSlow1040 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1040 * fSlow1041 + 1.0f));
		float fSlow1043 = 2.0f * fSlow1042;
		float fSlow1044 = 2.0f * fSlow1040;
		float fSlow1045 = 1.0f - fSlow1037;
		int iSlow1046 = iSlow313 >= 5;
		int iSlow1047 = iSlow313 >= 4;
		float fSlow1048 = std::max<float>(std::fabs(fSlow1030), 1.0f);
		float fSlow1049 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1048);
		float fSlow1050 = fSlow1048 * fSlow1029;
		float fSlow1051 = fSlow1030 + fSlow1029;
		float fSlow1052 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1029 * fSlow1051 + 1.0f));
		float fSlow1053 = fSlow1050 * fSlow1052;
		float fSlow1054 = 1.0f / fSlow1048;
		float fSlow1055 = fSlow1029 * fSlow1052;
		float fSlow1056 = 2.0f * fSlow1055;
		float fSlow1057 = 2.0f * fSlow1029;
		float fSlow1058 = std::max<float>(std::fabs(fSlow310), 1.0f);
		float fSlow1059 = 1.0f / fSlow1058;
		float fSlow1060 = fSlow1058 * fSlow302;
		float fSlow1061 = fSlow1060 * fSlow311;
		float fSlow1062 = ((iSlow304) ? fSlow308 : fSlow309);
		float fSlow1063 = std::pow(1e+01f, 0.025f * fSlow303);
		float fSlow1064 = (fSlow1063 + -1.0f) / fSlow305;
		float fSlow1065 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow300, 1.5676547f)));
		float fSlow1066 = 1.0f / fSlow305;
		float fSlow1067 = std::sqrt(fSlow1063);
		float fSlow1068 = fSlow1065 / fSlow1067;
		float fSlow1069 = fSlow1066 + fSlow1068;
		float fSlow1070 = fSlow1065 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1065 * fSlow1069 / fSlow1067 + 1.0f)) / fSlow1067;
		float fSlow1071 = 2.0f * fSlow1070;
		float fSlow1072 = 2.0f * fSlow1068;
		float fSlow1073 = NothingFaustDsp_faustpower2_f(fSlow1063);
		float fSlow1074 = fSlow1073 + -1.0f;
		float fSlow1075 = (1.0f - fSlow1063) / fSlow305;
		float fSlow1076 = fSlow1065 * fSlow1067;
		float fSlow1077 = fSlow1066 + fSlow1076;
		float fSlow1078 = fSlow1076 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1076 * fSlow1077 + 1.0f));
		float fSlow1079 = 2.0f * fSlow1078;
		float fSlow1080 = 2.0f * fSlow1076;
		float fSlow1081 = 1.0f - fSlow1073;
		int iSlow1082 = iSlow296 >= 5;
		int iSlow1083 = iSlow296 >= 4;
		float fSlow1084 = std::max<float>(std::fabs(fSlow1066), 1.0f);
		float fSlow1085 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1084);
		float fSlow1086 = fSlow1084 * fSlow1065;
		float fSlow1087 = fSlow1066 + fSlow1065;
		float fSlow1088 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1065 * fSlow1087 + 1.0f));
		float fSlow1089 = fSlow1086 * fSlow1088;
		float fSlow1090 = 1.0f / fSlow1084;
		float fSlow1091 = fSlow1065 * fSlow1088;
		float fSlow1092 = 2.0f * fSlow1091;
		float fSlow1093 = 2.0f * fSlow1065;
		float fSlow1094 = std::max<float>(std::fabs(fSlow293), 1.0f);
		float fSlow1095 = 1.0f / fSlow1094;
		float fSlow1096 = fSlow1094 * fSlow285;
		float fSlow1097 = fSlow1096 * fSlow294;
		float fSlow1098 = ((iSlow287) ? fSlow291 : fSlow292);
		float fSlow1099 = std::pow(1e+01f, 0.025f * fSlow286);
		float fSlow1100 = (fSlow1099 + -1.0f) / fSlow288;
		float fSlow1101 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow283, 1.5676547f)));
		float fSlow1102 = 1.0f / fSlow288;
		float fSlow1103 = std::sqrt(fSlow1099);
		float fSlow1104 = fSlow1101 / fSlow1103;
		float fSlow1105 = fSlow1102 + fSlow1104;
		float fSlow1106 = fSlow1101 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1101 * fSlow1105 / fSlow1103 + 1.0f)) / fSlow1103;
		float fSlow1107 = 2.0f * fSlow1106;
		float fSlow1108 = 2.0f * fSlow1104;
		float fSlow1109 = NothingFaustDsp_faustpower2_f(fSlow1099);
		float fSlow1110 = fSlow1109 + -1.0f;
		float fSlow1111 = (1.0f - fSlow1099) / fSlow288;
		float fSlow1112 = fSlow1101 * fSlow1103;
		float fSlow1113 = fSlow1102 + fSlow1112;
		float fSlow1114 = fSlow1112 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1112 * fSlow1113 + 1.0f));
		float fSlow1115 = 2.0f * fSlow1114;
		float fSlow1116 = 2.0f * fSlow1112;
		float fSlow1117 = 1.0f - fSlow1109;
		int iSlow1118 = iSlow279 >= 5;
		int iSlow1119 = iSlow279 >= 4;
		float fSlow1120 = std::max<float>(std::fabs(fSlow1102), 1.0f);
		float fSlow1121 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1120);
		float fSlow1122 = fSlow1120 * fSlow1101;
		float fSlow1123 = fSlow1102 + fSlow1101;
		float fSlow1124 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1101 * fSlow1123 + 1.0f));
		float fSlow1125 = fSlow1122 * fSlow1124;
		float fSlow1126 = 1.0f / fSlow1120;
		float fSlow1127 = fSlow1101 * fSlow1124;
		float fSlow1128 = 2.0f * fSlow1127;
		float fSlow1129 = 2.0f * fSlow1101;
		float fSlow1130 = std::max<float>(std::fabs(fSlow276), 1.0f);
		float fSlow1131 = 1.0f / fSlow1130;
		float fSlow1132 = fSlow1130 * fSlow268;
		float fSlow1133 = fSlow1132 * fSlow277;
		float fSlow1134 = ((iSlow270) ? fSlow274 : fSlow275);
		float fSlow1135 = std::pow(1e+01f, 0.025f * fSlow269);
		float fSlow1136 = (fSlow1135 + -1.0f) / fSlow271;
		float fSlow1137 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow266, 1.5676547f)));
		float fSlow1138 = 1.0f / fSlow271;
		float fSlow1139 = std::sqrt(fSlow1135);
		float fSlow1140 = fSlow1137 / fSlow1139;
		float fSlow1141 = fSlow1138 + fSlow1140;
		float fSlow1142 = fSlow1137 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1137 * fSlow1141 / fSlow1139 + 1.0f)) / fSlow1139;
		float fSlow1143 = 2.0f * fSlow1142;
		float fSlow1144 = 2.0f * fSlow1140;
		float fSlow1145 = NothingFaustDsp_faustpower2_f(fSlow1135);
		float fSlow1146 = fSlow1145 + -1.0f;
		float fSlow1147 = (1.0f - fSlow1135) / fSlow271;
		float fSlow1148 = fSlow1137 * fSlow1139;
		float fSlow1149 = fSlow1138 + fSlow1148;
		float fSlow1150 = fSlow1148 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1148 * fSlow1149 + 1.0f));
		float fSlow1151 = 2.0f * fSlow1150;
		float fSlow1152 = 2.0f * fSlow1148;
		float fSlow1153 = 1.0f - fSlow1145;
		int iSlow1154 = iSlow262 >= 5;
		int iSlow1155 = iSlow262 >= 4;
		float fSlow1156 = std::max<float>(std::fabs(fSlow1138), 1.0f);
		float fSlow1157 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1156);
		float fSlow1158 = fSlow1156 * fSlow1137;
		float fSlow1159 = fSlow1138 + fSlow1137;
		float fSlow1160 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1137 * fSlow1159 + 1.0f));
		float fSlow1161 = fSlow1158 * fSlow1160;
		float fSlow1162 = 1.0f / fSlow1156;
		float fSlow1163 = fSlow1137 * fSlow1160;
		float fSlow1164 = 2.0f * fSlow1163;
		float fSlow1165 = 2.0f * fSlow1137;
		float fSlow1166 = std::max<float>(std::fabs(fSlow259), 1.0f);
		float fSlow1167 = 1.0f / fSlow1166;
		float fSlow1168 = fSlow1166 * fSlow251;
		float fSlow1169 = fSlow1168 * fSlow260;
		float fSlow1170 = ((iSlow253) ? fSlow257 : fSlow258);
		float fSlow1171 = std::pow(1e+01f, 0.025f * fSlow252);
		float fSlow1172 = (fSlow1171 + -1.0f) / fSlow254;
		float fSlow1173 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow249, 1.5676547f)));
		float fSlow1174 = 1.0f / fSlow254;
		float fSlow1175 = std::sqrt(fSlow1171);
		float fSlow1176 = fSlow1173 / fSlow1175;
		float fSlow1177 = fSlow1174 + fSlow1176;
		float fSlow1178 = fSlow1173 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1173 * fSlow1177 / fSlow1175 + 1.0f)) / fSlow1175;
		float fSlow1179 = 2.0f * fSlow1178;
		float fSlow1180 = 2.0f * fSlow1176;
		float fSlow1181 = NothingFaustDsp_faustpower2_f(fSlow1171);
		float fSlow1182 = fSlow1181 + -1.0f;
		float fSlow1183 = (1.0f - fSlow1171) / fSlow254;
		float fSlow1184 = fSlow1173 * fSlow1175;
		float fSlow1185 = fSlow1174 + fSlow1184;
		float fSlow1186 = fSlow1184 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1184 * fSlow1185 + 1.0f));
		float fSlow1187 = 2.0f * fSlow1186;
		float fSlow1188 = 2.0f * fSlow1184;
		float fSlow1189 = 1.0f - fSlow1181;
		int iSlow1190 = iSlow245 >= 5;
		int iSlow1191 = iSlow245 >= 4;
		float fSlow1192 = std::max<float>(std::fabs(fSlow1174), 1.0f);
		float fSlow1193 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1192);
		float fSlow1194 = fSlow1192 * fSlow1173;
		float fSlow1195 = fSlow1174 + fSlow1173;
		float fSlow1196 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1173 * fSlow1195 + 1.0f));
		float fSlow1197 = fSlow1194 * fSlow1196;
		float fSlow1198 = 1.0f / fSlow1192;
		float fSlow1199 = fSlow1173 * fSlow1196;
		float fSlow1200 = 2.0f * fSlow1199;
		float fSlow1201 = 2.0f * fSlow1173;
		float fSlow1202 = std::max<float>(std::fabs(fSlow242), 1.0f);
		float fSlow1203 = 1.0f / fSlow1202;
		float fSlow1204 = fSlow1202 * fSlow234;
		float fSlow1205 = fSlow1204 * fSlow243;
		float fSlow1206 = ((iSlow236) ? fSlow240 : fSlow241);
		float fSlow1207 = std::pow(1e+01f, 0.025f * fSlow235);
		float fSlow1208 = (fSlow1207 + -1.0f) / fSlow237;
		float fSlow1209 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow232, 1.5676547f)));
		float fSlow1210 = 1.0f / fSlow237;
		float fSlow1211 = std::sqrt(fSlow1207);
		float fSlow1212 = fSlow1209 / fSlow1211;
		float fSlow1213 = fSlow1210 + fSlow1212;
		float fSlow1214 = fSlow1209 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1209 * fSlow1213 / fSlow1211 + 1.0f)) / fSlow1211;
		float fSlow1215 = 2.0f * fSlow1214;
		float fSlow1216 = 2.0f * fSlow1212;
		float fSlow1217 = NothingFaustDsp_faustpower2_f(fSlow1207);
		float fSlow1218 = fSlow1217 + -1.0f;
		float fSlow1219 = (1.0f - fSlow1207) / fSlow237;
		float fSlow1220 = fSlow1209 * fSlow1211;
		float fSlow1221 = fSlow1210 + fSlow1220;
		float fSlow1222 = fSlow1220 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1220 * fSlow1221 + 1.0f));
		float fSlow1223 = 2.0f * fSlow1222;
		float fSlow1224 = 2.0f * fSlow1220;
		float fSlow1225 = 1.0f - fSlow1217;
		int iSlow1226 = iSlow228 >= 5;
		int iSlow1227 = iSlow228 >= 4;
		float fSlow1228 = std::max<float>(std::fabs(fSlow1210), 1.0f);
		float fSlow1229 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1228);
		float fSlow1230 = fSlow1228 * fSlow1209;
		float fSlow1231 = fSlow1210 + fSlow1209;
		float fSlow1232 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1209 * fSlow1231 + 1.0f));
		float fSlow1233 = fSlow1230 * fSlow1232;
		float fSlow1234 = 1.0f / fSlow1228;
		float fSlow1235 = fSlow1209 * fSlow1232;
		float fSlow1236 = 2.0f * fSlow1235;
		float fSlow1237 = 2.0f * fSlow1209;
		float fSlow1238 = std::max<float>(std::fabs(fSlow225), 1.0f);
		float fSlow1239 = 1.0f / fSlow1238;
		float fSlow1240 = fSlow1238 * fSlow217;
		float fSlow1241 = fSlow1240 * fSlow226;
		float fSlow1242 = ((iSlow219) ? fSlow223 : fSlow224);
		float fSlow1243 = std::pow(1e+01f, 0.025f * fSlow218);
		float fSlow1244 = (fSlow1243 + -1.0f) / fSlow220;
		float fSlow1245 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow215, 1.5676547f)));
		float fSlow1246 = 1.0f / fSlow220;
		float fSlow1247 = std::sqrt(fSlow1243);
		float fSlow1248 = fSlow1245 / fSlow1247;
		float fSlow1249 = fSlow1246 + fSlow1248;
		float fSlow1250 = fSlow1245 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1245 * fSlow1249 / fSlow1247 + 1.0f)) / fSlow1247;
		float fSlow1251 = 2.0f * fSlow1250;
		float fSlow1252 = 2.0f * fSlow1248;
		float fSlow1253 = NothingFaustDsp_faustpower2_f(fSlow1243);
		float fSlow1254 = fSlow1253 + -1.0f;
		float fSlow1255 = (1.0f - fSlow1243) / fSlow220;
		float fSlow1256 = fSlow1245 * fSlow1247;
		float fSlow1257 = fSlow1246 + fSlow1256;
		float fSlow1258 = fSlow1256 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1256 * fSlow1257 + 1.0f));
		float fSlow1259 = 2.0f * fSlow1258;
		float fSlow1260 = 2.0f * fSlow1256;
		float fSlow1261 = 1.0f - fSlow1253;
		int iSlow1262 = iSlow211 >= 5;
		int iSlow1263 = iSlow211 >= 4;
		float fSlow1264 = std::max<float>(std::fabs(fSlow1246), 1.0f);
		float fSlow1265 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1264);
		float fSlow1266 = fSlow1264 * fSlow1245;
		float fSlow1267 = fSlow1246 + fSlow1245;
		float fSlow1268 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1245 * fSlow1267 + 1.0f));
		float fSlow1269 = fSlow1266 * fSlow1268;
		float fSlow1270 = 1.0f / fSlow1264;
		float fSlow1271 = fSlow1245 * fSlow1268;
		float fSlow1272 = 2.0f * fSlow1271;
		float fSlow1273 = 2.0f * fSlow1245;
		float fSlow1274 = std::max<float>(std::fabs(fSlow208), 1.0f);
		float fSlow1275 = 1.0f / fSlow1274;
		float fSlow1276 = fSlow1274 * fSlow200;
		float fSlow1277 = fSlow1276 * fSlow209;
		float fSlow1278 = ((iSlow202) ? fSlow206 : fSlow207);
		float fSlow1279 = std::pow(1e+01f, 0.025f * fSlow201);
		float fSlow1280 = (fSlow1279 + -1.0f) / fSlow203;
		float fSlow1281 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow198, 1.5676547f)));
		float fSlow1282 = 1.0f / fSlow203;
		float fSlow1283 = std::sqrt(fSlow1279);
		float fSlow1284 = fSlow1281 / fSlow1283;
		float fSlow1285 = fSlow1282 + fSlow1284;
		float fSlow1286 = fSlow1281 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1281 * fSlow1285 / fSlow1283 + 1.0f)) / fSlow1283;
		float fSlow1287 = 2.0f * fSlow1286;
		float fSlow1288 = 2.0f * fSlow1284;
		float fSlow1289 = NothingFaustDsp_faustpower2_f(fSlow1279);
		float fSlow1290 = fSlow1289 + -1.0f;
		float fSlow1291 = (1.0f - fSlow1279) / fSlow203;
		float fSlow1292 = fSlow1281 * fSlow1283;
		float fSlow1293 = fSlow1282 + fSlow1292;
		float fSlow1294 = fSlow1292 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1292 * fSlow1293 + 1.0f));
		float fSlow1295 = 2.0f * fSlow1294;
		float fSlow1296 = 2.0f * fSlow1292;
		float fSlow1297 = 1.0f - fSlow1289;
		int iSlow1298 = iSlow194 >= 5;
		int iSlow1299 = iSlow194 >= 4;
		float fSlow1300 = std::max<float>(std::fabs(fSlow1282), 1.0f);
		float fSlow1301 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1300);
		float fSlow1302 = fSlow1300 * fSlow1281;
		float fSlow1303 = fSlow1282 + fSlow1281;
		float fSlow1304 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1281 * fSlow1303 + 1.0f));
		float fSlow1305 = fSlow1302 * fSlow1304;
		float fSlow1306 = 1.0f / fSlow1300;
		float fSlow1307 = fSlow1281 * fSlow1304;
		float fSlow1308 = 2.0f * fSlow1307;
		float fSlow1309 = 2.0f * fSlow1281;
		float fSlow1310 = std::max<float>(std::fabs(fSlow191), 1.0f);
		float fSlow1311 = 1.0f / fSlow1310;
		float fSlow1312 = fSlow1310 * fSlow183;
		float fSlow1313 = fSlow1312 * fSlow192;
		float fSlow1314 = ((iSlow185) ? fSlow189 : fSlow190);
		float fSlow1315 = std::pow(1e+01f, 0.025f * fSlow184);
		float fSlow1316 = (fSlow1315 + -1.0f) / fSlow186;
		float fSlow1317 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow181, 1.5676547f)));
		float fSlow1318 = 1.0f / fSlow186;
		float fSlow1319 = std::sqrt(fSlow1315);
		float fSlow1320 = fSlow1317 / fSlow1319;
		float fSlow1321 = fSlow1318 + fSlow1320;
		float fSlow1322 = fSlow1317 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1317 * fSlow1321 / fSlow1319 + 1.0f)) / fSlow1319;
		float fSlow1323 = 2.0f * fSlow1322;
		float fSlow1324 = 2.0f * fSlow1320;
		float fSlow1325 = NothingFaustDsp_faustpower2_f(fSlow1315);
		float fSlow1326 = fSlow1325 + -1.0f;
		float fSlow1327 = (1.0f - fSlow1315) / fSlow186;
		float fSlow1328 = fSlow1317 * fSlow1319;
		float fSlow1329 = fSlow1318 + fSlow1328;
		float fSlow1330 = fSlow1328 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1328 * fSlow1329 + 1.0f));
		float fSlow1331 = 2.0f * fSlow1330;
		float fSlow1332 = 2.0f * fSlow1328;
		float fSlow1333 = 1.0f - fSlow1325;
		int iSlow1334 = iSlow177 >= 5;
		int iSlow1335 = iSlow177 >= 4;
		float fSlow1336 = std::max<float>(std::fabs(fSlow1318), 1.0f);
		float fSlow1337 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1336);
		float fSlow1338 = fSlow1336 * fSlow1317;
		float fSlow1339 = fSlow1318 + fSlow1317;
		float fSlow1340 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1317 * fSlow1339 + 1.0f));
		float fSlow1341 = fSlow1338 * fSlow1340;
		float fSlow1342 = 1.0f / fSlow1336;
		float fSlow1343 = fSlow1317 * fSlow1340;
		float fSlow1344 = 2.0f * fSlow1343;
		float fSlow1345 = 2.0f * fSlow1317;
		float fSlow1346 = std::max<float>(std::fabs(fSlow174), 1.0f);
		float fSlow1347 = 1.0f / fSlow1346;
		float fSlow1348 = fSlow1346 * fSlow166;
		float fSlow1349 = fSlow1348 * fSlow175;
		float fSlow1350 = ((iSlow168) ? fSlow172 : fSlow173);
		float fSlow1351 = std::pow(1e+01f, 0.025f * fSlow167);
		float fSlow1352 = (fSlow1351 + -1.0f) / fSlow169;
		float fSlow1353 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow164, 1.5676547f)));
		float fSlow1354 = 1.0f / fSlow169;
		float fSlow1355 = std::sqrt(fSlow1351);
		float fSlow1356 = fSlow1353 / fSlow1355;
		float fSlow1357 = fSlow1354 + fSlow1356;
		float fSlow1358 = fSlow1353 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1353 * fSlow1357 / fSlow1355 + 1.0f)) / fSlow1355;
		float fSlow1359 = 2.0f * fSlow1358;
		float fSlow1360 = 2.0f * fSlow1356;
		float fSlow1361 = NothingFaustDsp_faustpower2_f(fSlow1351);
		float fSlow1362 = fSlow1361 + -1.0f;
		float fSlow1363 = (1.0f - fSlow1351) / fSlow169;
		float fSlow1364 = fSlow1353 * fSlow1355;
		float fSlow1365 = fSlow1354 + fSlow1364;
		float fSlow1366 = fSlow1364 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1364 * fSlow1365 + 1.0f));
		float fSlow1367 = 2.0f * fSlow1366;
		float fSlow1368 = 2.0f * fSlow1364;
		float fSlow1369 = 1.0f - fSlow1361;
		int iSlow1370 = iSlow160 >= 5;
		int iSlow1371 = iSlow160 >= 4;
		float fSlow1372 = std::max<float>(std::fabs(fSlow1354), 1.0f);
		float fSlow1373 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1372);
		float fSlow1374 = fSlow1372 * fSlow1353;
		float fSlow1375 = fSlow1354 + fSlow1353;
		float fSlow1376 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1353 * fSlow1375 + 1.0f));
		float fSlow1377 = fSlow1374 * fSlow1376;
		float fSlow1378 = 1.0f / fSlow1372;
		float fSlow1379 = fSlow1353 * fSlow1376;
		float fSlow1380 = 2.0f * fSlow1379;
		float fSlow1381 = 2.0f * fSlow1353;
		float fSlow1382 = std::max<float>(std::fabs(fSlow157), 1.0f);
		float fSlow1383 = 1.0f / fSlow1382;
		float fSlow1384 = fSlow1382 * fSlow149;
		float fSlow1385 = fSlow1384 * fSlow158;
		float fSlow1386 = ((iSlow151) ? fSlow155 : fSlow156);
		float fSlow1387 = std::pow(1e+01f, 0.025f * fSlow150);
		float fSlow1388 = (fSlow1387 + -1.0f) / fSlow152;
		float fSlow1389 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow147, 1.5676547f)));
		float fSlow1390 = 1.0f / fSlow152;
		float fSlow1391 = std::sqrt(fSlow1387);
		float fSlow1392 = fSlow1389 / fSlow1391;
		float fSlow1393 = fSlow1390 + fSlow1392;
		float fSlow1394 = fSlow1389 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1389 * fSlow1393 / fSlow1391 + 1.0f)) / fSlow1391;
		float fSlow1395 = 2.0f * fSlow1394;
		float fSlow1396 = 2.0f * fSlow1392;
		float fSlow1397 = NothingFaustDsp_faustpower2_f(fSlow1387);
		float fSlow1398 = fSlow1397 + -1.0f;
		float fSlow1399 = (1.0f - fSlow1387) / fSlow152;
		float fSlow1400 = fSlow1389 * fSlow1391;
		float fSlow1401 = fSlow1390 + fSlow1400;
		float fSlow1402 = fSlow1400 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1400 * fSlow1401 + 1.0f));
		float fSlow1403 = 2.0f * fSlow1402;
		float fSlow1404 = 2.0f * fSlow1400;
		float fSlow1405 = 1.0f - fSlow1397;
		int iSlow1406 = iSlow143 >= 5;
		int iSlow1407 = iSlow143 >= 4;
		float fSlow1408 = std::max<float>(std::fabs(fSlow1390), 1.0f);
		float fSlow1409 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1408);
		float fSlow1410 = fSlow1408 * fSlow1389;
		float fSlow1411 = fSlow1390 + fSlow1389;
		float fSlow1412 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1389 * fSlow1411 + 1.0f));
		float fSlow1413 = fSlow1410 * fSlow1412;
		float fSlow1414 = 1.0f / fSlow1408;
		float fSlow1415 = fSlow1389 * fSlow1412;
		float fSlow1416 = 2.0f * fSlow1415;
		float fSlow1417 = 2.0f * fSlow1389;
		float fSlow1418 = std::max<float>(std::fabs(fSlow140), 1.0f);
		float fSlow1419 = 1.0f / fSlow1418;
		float fSlow1420 = fSlow1418 * fSlow132;
		float fSlow1421 = fSlow1420 * fSlow141;
		float fSlow1422 = ((iSlow134) ? fSlow138 : fSlow139);
		float fSlow1423 = std::pow(1e+01f, 0.025f * fSlow133);
		float fSlow1424 = (fSlow1423 + -1.0f) / fSlow135;
		float fSlow1425 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow130, 1.5676547f)));
		float fSlow1426 = 1.0f / fSlow135;
		float fSlow1427 = std::sqrt(fSlow1423);
		float fSlow1428 = fSlow1425 / fSlow1427;
		float fSlow1429 = fSlow1426 + fSlow1428;
		float fSlow1430 = fSlow1425 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1425 * fSlow1429 / fSlow1427 + 1.0f)) / fSlow1427;
		float fSlow1431 = 2.0f * fSlow1430;
		float fSlow1432 = 2.0f * fSlow1428;
		float fSlow1433 = NothingFaustDsp_faustpower2_f(fSlow1423);
		float fSlow1434 = fSlow1433 + -1.0f;
		float fSlow1435 = (1.0f - fSlow1423) / fSlow135;
		float fSlow1436 = fSlow1425 * fSlow1427;
		float fSlow1437 = fSlow1426 + fSlow1436;
		float fSlow1438 = fSlow1436 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1436 * fSlow1437 + 1.0f));
		float fSlow1439 = 2.0f * fSlow1438;
		float fSlow1440 = 2.0f * fSlow1436;
		float fSlow1441 = 1.0f - fSlow1433;
		int iSlow1442 = iSlow126 >= 5;
		int iSlow1443 = iSlow126 >= 4;
		float fSlow1444 = std::max<float>(std::fabs(fSlow1426), 1.0f);
		float fSlow1445 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1444);
		float fSlow1446 = fSlow1444 * fSlow1425;
		float fSlow1447 = fSlow1426 + fSlow1425;
		float fSlow1448 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1425 * fSlow1447 + 1.0f));
		float fSlow1449 = fSlow1446 * fSlow1448;
		float fSlow1450 = 1.0f / fSlow1444;
		float fSlow1451 = fSlow1425 * fSlow1448;
		float fSlow1452 = 2.0f * fSlow1451;
		float fSlow1453 = 2.0f * fSlow1425;
		float fSlow1454 = std::max<float>(std::fabs(fSlow123), 1.0f);
		float fSlow1455 = 1.0f / fSlow1454;
		float fSlow1456 = fSlow1454 * fSlow115;
		float fSlow1457 = fSlow1456 * fSlow124;
		float fSlow1458 = ((iSlow117) ? fSlow121 : fSlow122);
		float fSlow1459 = std::pow(1e+01f, 0.025f * fSlow116);
		float fSlow1460 = (fSlow1459 + -1.0f) / fSlow118;
		float fSlow1461 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow113, 1.5676547f)));
		float fSlow1462 = 1.0f / fSlow118;
		float fSlow1463 = std::sqrt(fSlow1459);
		float fSlow1464 = fSlow1461 / fSlow1463;
		float fSlow1465 = fSlow1462 + fSlow1464;
		float fSlow1466 = fSlow1461 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1461 * fSlow1465 / fSlow1463 + 1.0f)) / fSlow1463;
		float fSlow1467 = 2.0f * fSlow1466;
		float fSlow1468 = 2.0f * fSlow1464;
		float fSlow1469 = NothingFaustDsp_faustpower2_f(fSlow1459);
		float fSlow1470 = fSlow1469 + -1.0f;
		float fSlow1471 = (1.0f - fSlow1459) / fSlow118;
		float fSlow1472 = fSlow1461 * fSlow1463;
		float fSlow1473 = fSlow1462 + fSlow1472;
		float fSlow1474 = fSlow1472 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1472 * fSlow1473 + 1.0f));
		float fSlow1475 = 2.0f * fSlow1474;
		float fSlow1476 = 2.0f * fSlow1472;
		float fSlow1477 = 1.0f - fSlow1469;
		int iSlow1478 = iSlow109 >= 5;
		int iSlow1479 = iSlow109 >= 4;
		float fSlow1480 = std::max<float>(std::fabs(fSlow1462), 1.0f);
		float fSlow1481 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1480);
		float fSlow1482 = fSlow1480 * fSlow1461;
		float fSlow1483 = fSlow1462 + fSlow1461;
		float fSlow1484 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1461 * fSlow1483 + 1.0f));
		float fSlow1485 = fSlow1482 * fSlow1484;
		float fSlow1486 = 1.0f / fSlow1480;
		float fSlow1487 = fSlow1461 * fSlow1484;
		float fSlow1488 = 2.0f * fSlow1487;
		float fSlow1489 = 2.0f * fSlow1461;
		float fSlow1490 = std::max<float>(std::fabs(fSlow106), 1.0f);
		float fSlow1491 = 1.0f / fSlow1490;
		float fSlow1492 = fSlow1490 * fSlow98;
		float fSlow1493 = fSlow1492 * fSlow107;
		float fSlow1494 = ((iSlow100) ? fSlow104 : fSlow105);
		float fSlow1495 = std::pow(1e+01f, 0.025f * fSlow99);
		float fSlow1496 = (fSlow1495 + -1.0f) / fSlow101;
		float fSlow1497 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow96, 1.5676547f)));
		float fSlow1498 = 1.0f / fSlow101;
		float fSlow1499 = std::sqrt(fSlow1495);
		float fSlow1500 = fSlow1497 / fSlow1499;
		float fSlow1501 = fSlow1498 + fSlow1500;
		float fSlow1502 = fSlow1497 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1497 * fSlow1501 / fSlow1499 + 1.0f)) / fSlow1499;
		float fSlow1503 = 2.0f * fSlow1502;
		float fSlow1504 = 2.0f * fSlow1500;
		float fSlow1505 = NothingFaustDsp_faustpower2_f(fSlow1495);
		float fSlow1506 = fSlow1505 + -1.0f;
		float fSlow1507 = (1.0f - fSlow1495) / fSlow101;
		float fSlow1508 = fSlow1497 * fSlow1499;
		float fSlow1509 = fSlow1498 + fSlow1508;
		float fSlow1510 = fSlow1508 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1508 * fSlow1509 + 1.0f));
		float fSlow1511 = 2.0f * fSlow1510;
		float fSlow1512 = 2.0f * fSlow1508;
		float fSlow1513 = 1.0f - fSlow1505;
		int iSlow1514 = iSlow92 >= 5;
		int iSlow1515 = iSlow92 >= 4;
		float fSlow1516 = std::max<float>(std::fabs(fSlow1498), 1.0f);
		float fSlow1517 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1516);
		float fSlow1518 = fSlow1516 * fSlow1497;
		float fSlow1519 = fSlow1498 + fSlow1497;
		float fSlow1520 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1497 * fSlow1519 + 1.0f));
		float fSlow1521 = fSlow1518 * fSlow1520;
		float fSlow1522 = 1.0f / fSlow1516;
		float fSlow1523 = fSlow1497 * fSlow1520;
		float fSlow1524 = 2.0f * fSlow1523;
		float fSlow1525 = 2.0f * fSlow1497;
		float fSlow1526 = std::max<float>(std::fabs(fSlow89), 1.0f);
		float fSlow1527 = 1.0f / fSlow1526;
		float fSlow1528 = fSlow1526 * fSlow81;
		float fSlow1529 = fSlow1528 * fSlow90;
		float fSlow1530 = ((iSlow83) ? fSlow87 : fSlow88);
		float fSlow1531 = std::pow(1e+01f, 0.025f * fSlow82);
		float fSlow1532 = (fSlow1531 + -1.0f) / fSlow84;
		float fSlow1533 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow79, 1.5676547f)));
		float fSlow1534 = 1.0f / fSlow84;
		float fSlow1535 = std::sqrt(fSlow1531);
		float fSlow1536 = fSlow1533 / fSlow1535;
		float fSlow1537 = fSlow1534 + fSlow1536;
		float fSlow1538 = fSlow1533 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1533 * fSlow1537 / fSlow1535 + 1.0f)) / fSlow1535;
		float fSlow1539 = 2.0f * fSlow1538;
		float fSlow1540 = 2.0f * fSlow1536;
		float fSlow1541 = NothingFaustDsp_faustpower2_f(fSlow1531);
		float fSlow1542 = fSlow1541 + -1.0f;
		float fSlow1543 = (1.0f - fSlow1531) / fSlow84;
		float fSlow1544 = fSlow1533 * fSlow1535;
		float fSlow1545 = fSlow1534 + fSlow1544;
		float fSlow1546 = fSlow1544 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1544 * fSlow1545 + 1.0f));
		float fSlow1547 = 2.0f * fSlow1546;
		float fSlow1548 = 2.0f * fSlow1544;
		float fSlow1549 = 1.0f - fSlow1541;
		int iSlow1550 = iSlow75 >= 5;
		int iSlow1551 = iSlow75 >= 4;
		float fSlow1552 = std::max<float>(std::fabs(fSlow1534), 1.0f);
		float fSlow1553 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1552);
		float fSlow1554 = fSlow1552 * fSlow1533;
		float fSlow1555 = fSlow1534 + fSlow1533;
		float fSlow1556 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1533 * fSlow1555 + 1.0f));
		float fSlow1557 = fSlow1554 * fSlow1556;
		float fSlow1558 = 1.0f / fSlow1552;
		float fSlow1559 = fSlow1533 * fSlow1556;
		float fSlow1560 = 2.0f * fSlow1559;
		float fSlow1561 = 2.0f * fSlow1533;
		float fSlow1562 = std::max<float>(std::fabs(fSlow72), 1.0f);
		float fSlow1563 = 1.0f / fSlow1562;
		float fSlow1564 = fSlow1562 * fSlow64;
		float fSlow1565 = fSlow1564 * fSlow73;
		float fSlow1566 = ((iSlow66) ? fSlow70 : fSlow71);
		float fSlow1567 = std::pow(1e+01f, 0.025f * fSlow65);
		float fSlow1568 = (fSlow1567 + -1.0f) / fSlow67;
		float fSlow1569 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow62, 1.5676547f)));
		float fSlow1570 = 1.0f / fSlow67;
		float fSlow1571 = std::sqrt(fSlow1567);
		float fSlow1572 = fSlow1569 / fSlow1571;
		float fSlow1573 = fSlow1570 + fSlow1572;
		float fSlow1574 = fSlow1569 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1569 * fSlow1573 / fSlow1571 + 1.0f)) / fSlow1571;
		float fSlow1575 = 2.0f * fSlow1574;
		float fSlow1576 = 2.0f * fSlow1572;
		float fSlow1577 = NothingFaustDsp_faustpower2_f(fSlow1567);
		float fSlow1578 = fSlow1577 + -1.0f;
		float fSlow1579 = (1.0f - fSlow1567) / fSlow67;
		float fSlow1580 = fSlow1569 * fSlow1571;
		float fSlow1581 = fSlow1570 + fSlow1580;
		float fSlow1582 = fSlow1580 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1580 * fSlow1581 + 1.0f));
		float fSlow1583 = 2.0f * fSlow1582;
		float fSlow1584 = 2.0f * fSlow1580;
		float fSlow1585 = 1.0f - fSlow1577;
		int iSlow1586 = iSlow58 >= 5;
		int iSlow1587 = iSlow58 >= 4;
		float fSlow1588 = std::max<float>(std::fabs(fSlow1570), 1.0f);
		float fSlow1589 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1588);
		float fSlow1590 = fSlow1588 * fSlow1569;
		float fSlow1591 = fSlow1570 + fSlow1569;
		float fSlow1592 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1569 * fSlow1591 + 1.0f));
		float fSlow1593 = fSlow1590 * fSlow1592;
		float fSlow1594 = 1.0f / fSlow1588;
		float fSlow1595 = fSlow1569 * fSlow1592;
		float fSlow1596 = 2.0f * fSlow1595;
		float fSlow1597 = 2.0f * fSlow1569;
		float fSlow1598 = std::max<float>(std::fabs(fSlow55), 1.0f);
		float fSlow1599 = 1.0f / fSlow1598;
		float fSlow1600 = fSlow1598 * fSlow47;
		float fSlow1601 = fSlow1600 * fSlow56;
		float fSlow1602 = ((iSlow49) ? fSlow53 : fSlow54);
		float fSlow1603 = std::pow(1e+01f, 0.025f * fSlow48);
		float fSlow1604 = (fSlow1603 + -1.0f) / fSlow50;
		float fSlow1605 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow45, 1.5676547f)));
		float fSlow1606 = 1.0f / fSlow50;
		float fSlow1607 = std::sqrt(fSlow1603);
		float fSlow1608 = fSlow1605 / fSlow1607;
		float fSlow1609 = fSlow1606 + fSlow1608;
		float fSlow1610 = fSlow1605 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1605 * fSlow1609 / fSlow1607 + 1.0f)) / fSlow1607;
		float fSlow1611 = 2.0f * fSlow1610;
		float fSlow1612 = 2.0f * fSlow1608;
		float fSlow1613 = NothingFaustDsp_faustpower2_f(fSlow1603);
		float fSlow1614 = fSlow1613 + -1.0f;
		float fSlow1615 = (1.0f - fSlow1603) / fSlow50;
		float fSlow1616 = fSlow1605 * fSlow1607;
		float fSlow1617 = fSlow1606 + fSlow1616;
		float fSlow1618 = fSlow1616 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1616 * fSlow1617 + 1.0f));
		float fSlow1619 = 2.0f * fSlow1618;
		float fSlow1620 = 2.0f * fSlow1616;
		float fSlow1621 = 1.0f - fSlow1613;
		int iSlow1622 = iSlow41 >= 5;
		int iSlow1623 = iSlow41 >= 4;
		float fSlow1624 = std::max<float>(std::fabs(fSlow1606), 1.0f);
		float fSlow1625 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1624);
		float fSlow1626 = fSlow1624 * fSlow1605;
		float fSlow1627 = fSlow1606 + fSlow1605;
		float fSlow1628 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1605 * fSlow1627 + 1.0f));
		float fSlow1629 = fSlow1626 * fSlow1628;
		float fSlow1630 = 1.0f / fSlow1624;
		float fSlow1631 = fSlow1605 * fSlow1628;
		float fSlow1632 = 2.0f * fSlow1631;
		float fSlow1633 = 2.0f * fSlow1605;
		float fSlow1634 = std::max<float>(std::fabs(fSlow38), 1.0f);
		float fSlow1635 = 1.0f / fSlow1634;
		float fSlow1636 = fSlow1634 * fSlow30;
		float fSlow1637 = fSlow1636 * fSlow39;
		float fSlow1638 = ((iSlow32) ? fSlow36 : fSlow37);
		float fSlow1639 = std::pow(1e+01f, 0.025f * fSlow31);
		float fSlow1640 = (fSlow1639 + -1.0f) / fSlow33;
		float fSlow1641 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow28, 1.5676547f)));
		float fSlow1642 = 1.0f / fSlow33;
		float fSlow1643 = std::sqrt(fSlow1639);
		float fSlow1644 = fSlow1641 / fSlow1643;
		float fSlow1645 = fSlow1642 + fSlow1644;
		float fSlow1646 = fSlow1641 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1641 * fSlow1645 / fSlow1643 + 1.0f)) / fSlow1643;
		float fSlow1647 = 2.0f * fSlow1646;
		float fSlow1648 = 2.0f * fSlow1644;
		float fSlow1649 = NothingFaustDsp_faustpower2_f(fSlow1639);
		float fSlow1650 = fSlow1649 + -1.0f;
		float fSlow1651 = (1.0f - fSlow1639) / fSlow33;
		float fSlow1652 = fSlow1641 * fSlow1643;
		float fSlow1653 = fSlow1642 + fSlow1652;
		float fSlow1654 = fSlow1652 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1652 * fSlow1653 + 1.0f));
		float fSlow1655 = 2.0f * fSlow1654;
		float fSlow1656 = 2.0f * fSlow1652;
		float fSlow1657 = 1.0f - fSlow1649;
		int iSlow1658 = iSlow24 >= 5;
		int iSlow1659 = iSlow24 >= 4;
		float fSlow1660 = std::max<float>(std::fabs(fSlow1642), 1.0f);
		float fSlow1661 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1660);
		float fSlow1662 = fSlow1660 * fSlow1641;
		float fSlow1663 = fSlow1642 + fSlow1641;
		float fSlow1664 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1641 * fSlow1663 + 1.0f));
		float fSlow1665 = fSlow1662 * fSlow1664;
		float fSlow1666 = 1.0f / fSlow1660;
		float fSlow1667 = fSlow1641 * fSlow1664;
		float fSlow1668 = 2.0f * fSlow1667;
		float fSlow1669 = 2.0f * fSlow1641;
		float fSlow1670 = std::max<float>(std::fabs(fSlow21), 1.0f);
		float fSlow1671 = 1.0f / fSlow1670;
		float fSlow1672 = fSlow1670 * fSlow13;
		float fSlow1673 = fSlow1672 * fSlow22;
		float fSlow1674 = ((iSlow15) ? fSlow19 : fSlow20);
		float fSlow1675 = std::pow(1e+01f, 0.025f * fSlow14);
		float fSlow1676 = (fSlow1675 + -1.0f) / fSlow16;
		float fSlow1677 = std::tan(std::max<float>(0.0f, std::min<float>(fConst26 * fSlow11, 1.5676547f)));
		float fSlow1678 = 1.0f / fSlow16;
		float fSlow1679 = std::sqrt(fSlow1675);
		float fSlow1680 = fSlow1677 / fSlow1679;
		float fSlow1681 = fSlow1678 + fSlow1680;
		float fSlow1682 = fSlow1677 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1677 * fSlow1681 / fSlow1679 + 1.0f)) / fSlow1679;
		float fSlow1683 = 2.0f * fSlow1682;
		float fSlow1684 = 2.0f * fSlow1680;
		float fSlow1685 = NothingFaustDsp_faustpower2_f(fSlow1675);
		float fSlow1686 = fSlow1685 + -1.0f;
		float fSlow1687 = (1.0f - fSlow1675) / fSlow16;
		float fSlow1688 = fSlow1677 * fSlow1679;
		float fSlow1689 = fSlow1678 + fSlow1688;
		float fSlow1690 = fSlow1688 * std::min<float>(3.4028235e+38f, 1.0f / (fSlow1688 * fSlow1689 + 1.0f));
		float fSlow1691 = 2.0f * fSlow1690;
		float fSlow1692 = 2.0f * fSlow1688;
		float fSlow1693 = 1.0f - fSlow1685;
		int iSlow1694 = iSlow7 >= 5;
		int iSlow1695 = iSlow7 >= 4;
		float fSlow1696 = std::max<float>(std::fabs(fSlow1678), 1.0f);
		float fSlow1697 = 1.0f / NothingFaustDsp_faustpower2_f(fSlow1696);
		float fSlow1698 = fSlow1696 * fSlow1677;
		float fSlow1699 = fSlow1678 + fSlow1677;
		float fSlow1700 = std::min<float>(3.4028235e+38f, 1.0f / (fSlow1677 * fSlow1699 + 1.0f));
		float fSlow1701 = fSlow1698 * fSlow1700;
		float fSlow1702 = 1.0f / fSlow1696;
		float fSlow1703 = fSlow1677 * fSlow1700;
		float fSlow1704 = 2.0f * fSlow1703;
		float fSlow1705 = 2.0f * fSlow1677;
		float fSlow1706 = std::pow(1e+01f, 0.05f * fSlow4);
		float fSlow1707 = 2.0f * static_cast<float>(fCheckbox36);
		float fSlow1708 = 1.0f / std::max<float>(1.1920929e-07f, static_cast<float>(fHslider99)) + -1.0f;
		float fSlow1709 = static_cast<float>(fHslider100);
		for (int i0 = 0; i0 < count; i0 = faust_wrap_add(i0, 1)) {
			float fTemp0 = static_cast<float>(input0[i0]);
			float fTemp1 = static_cast<float>(input1[i0]);
			float fTemp2 = fTemp0 + fTemp1;
			float fTemp3 = fSlow552 * (fTemp0 - fTemp1);
			float fTemp4 = fTemp2 + fTemp3;
			float fTemp5 = fSlow551 * fTemp4;
			float fTemp6 = fTemp5 - fSlow554 * (fSlow548 * fRec7[1] + fSlow554 * (fSlow555 * fRec7[1] + fRec8[1]));
			float fTemp7 = fRec7[1] + fSlow556 * fTemp6;
			fRec7[0] = 2.0f * fTemp7 - fRec7[1];
			float fTemp8 = fRec8[1] + fSlow555 * fTemp7;
			fRec8[0] = 2.0f * fTemp8 - fRec8[1];
			float fTemp9 = fTemp5 - (fSlow564 * fRec9[1] + fRec10[1]);
			fRec9[0] = fRec9[1] + fSlow566 * fTemp9;
			float fTemp10 = fRec9[1] + fSlow565 * fTemp9;
			fRec10[0] = fRec10[1] + fSlow567 * fTemp10;
			float fTemp11 = fTemp5 - (fSlow573 * fRec11[1] + fRec12[1]);
			fRec11[0] = fRec11[1] + fSlow575 * fTemp11;
			float fTemp12 = fRec11[1] + fSlow574 * fTemp11;
			fRec12[0] = fRec12[1] + fSlow576 * fTemp12;
			float fTemp13 = fTemp5 - fSlow586 * (fSlow561 * fRec13[1] + fSlow586 * (fSlow582 * fRec13[1] + fRec14[1]));
			float fTemp14 = fRec13[1] + fSlow585 * fTemp13;
			fRec13[0] = 2.0f * fTemp14 - fRec13[1];
			float fTemp15 = fRec14[1] + fSlow582 * fTemp14;
			fRec14[0] = 2.0f * fTemp15 - fRec14[1];
			float fTemp16 = fTemp5 - (fSlow583 * fRec15[1] + fRec16[1]);
			fRec15[0] = fRec15[1] + fSlow588 * fTemp16;
			float fTemp17 = fRec15[1] + fSlow587 * fTemp16;
			fRec16[0] = fRec16[1] + fSlow589 * fTemp17;
			float fTemp18 = ((iSlow535) ? ((iSlow578) ? fTemp5 - fSlow561 * fTemp17 : ((iSlow579) ? fSlow584 * fTemp13 : fSlow581 * fTemp15)) : ((iSlow536) ? fSlow558 * (fSlow570 * fTemp4 + fSlow571 * fTemp12) + fSlow577 * (fRec12[1] + fSlow572 * fTemp12) : ((iSlow537) ? fTemp5 + fSlow559 * fTemp10 + fSlow569 * (fRec10[1] + fSlow563 * fTemp10) : fSlow549 * fTemp6 + fSlow554 * (fSlow557 * fTemp7 + fSlow554 * fTemp8))));
			float fTemp19 = ((iSlow533) ? fTemp18 : ((iSlow533) ? 0.0f : fTemp18));
			float fTemp20 = fTemp19 - fSlow591 * (fSlow531 * fRec17[1] + fSlow591 * (fSlow592 * fRec17[1] + fRec18[1]));
			float fTemp21 = fRec17[1] + fSlow593 * fTemp20;
			fRec17[0] = 2.0f * fTemp21 - fRec17[1];
			float fTemp22 = fRec18[1] + fSlow592 * fTemp21;
			fRec18[0] = 2.0f * fTemp22 - fRec18[1];
			float fTemp23 = fTemp19 - (fSlow601 * fRec19[1] + fRec20[1]);
			fRec19[0] = fRec19[1] + fSlow603 * fTemp23;
			float fTemp24 = fRec19[1] + fSlow602 * fTemp23;
			fRec20[0] = fRec20[1] + fSlow604 * fTemp24;
			float fTemp25 = fTemp19 - (fSlow609 * fRec21[1] + fRec22[1]);
			fRec21[0] = fRec21[1] + fSlow611 * fTemp25;
			float fTemp26 = fRec21[1] + fSlow610 * fTemp25;
			fRec22[0] = fRec22[1] + fSlow612 * fTemp26;
			float fTemp27 = fTemp19 - fSlow622 * (fSlow598 * fRec23[1] + fSlow622 * (fSlow618 * fRec23[1] + fRec24[1]));
			float fTemp28 = fRec23[1] + fSlow621 * fTemp27;
			fRec23[0] = 2.0f * fTemp28 - fRec23[1];
			float fTemp29 = fRec24[1] + fSlow618 * fTemp28;
			fRec24[0] = 2.0f * fTemp29 - fRec24[1];
			float fTemp30 = fTemp19 - (fSlow619 * fRec25[1] + fRec26[1]);
			fRec25[0] = fRec25[1] + fSlow624 * fTemp30;
			float fTemp31 = fRec25[1] + fSlow623 * fTemp30;
			fRec26[0] = fRec26[1] + fSlow625 * fTemp31;
			float fTemp32 = ((iSlow518) ? ((iSlow614) ? fTemp19 - fSlow598 * fTemp31 : ((iSlow615) ? fSlow620 * fTemp27 : fSlow617 * fTemp29)) : ((iSlow519) ? fSlow595 * (fSlow595 * fTemp19 + fSlow607 * fTemp26) + fSlow613 * (fRec22[1] + fSlow608 * fTemp26) : ((iSlow520) ? fTemp19 + fSlow596 * fTemp24 + fSlow606 * (fRec20[1] + fSlow600 * fTemp24) : fSlow532 * fTemp20 + fSlow591 * (fSlow594 * fTemp21 + fSlow591 * fTemp22))));
			float fTemp33 = ((iSlow516) ? fTemp32 : ((iSlow516) ? 0.0f : fTemp32));
			float fTemp34 = fTemp33 - fSlow627 * (fSlow514 * fRec27[1] + fSlow627 * (fSlow628 * fRec27[1] + fRec28[1]));
			float fTemp35 = fRec27[1] + fSlow629 * fTemp34;
			fRec27[0] = 2.0f * fTemp35 - fRec27[1];
			float fTemp36 = fRec28[1] + fSlow628 * fTemp35;
			fRec28[0] = 2.0f * fTemp36 - fRec28[1];
			float fTemp37 = fTemp33 - (fSlow637 * fRec29[1] + fRec30[1]);
			fRec29[0] = fRec29[1] + fSlow639 * fTemp37;
			float fTemp38 = fRec29[1] + fSlow638 * fTemp37;
			fRec30[0] = fRec30[1] + fSlow640 * fTemp38;
			float fTemp39 = fTemp33 - (fSlow645 * fRec31[1] + fRec32[1]);
			fRec31[0] = fRec31[1] + fSlow647 * fTemp39;
			float fTemp40 = fRec31[1] + fSlow646 * fTemp39;
			fRec32[0] = fRec32[1] + fSlow648 * fTemp40;
			float fTemp41 = fTemp33 - fSlow658 * (fSlow634 * fRec33[1] + fSlow658 * (fSlow654 * fRec33[1] + fRec34[1]));
			float fTemp42 = fRec33[1] + fSlow657 * fTemp41;
			fRec33[0] = 2.0f * fTemp42 - fRec33[1];
			float fTemp43 = fRec34[1] + fSlow654 * fTemp42;
			fRec34[0] = 2.0f * fTemp43 - fRec34[1];
			float fTemp44 = fTemp33 - (fSlow655 * fRec35[1] + fRec36[1]);
			fRec35[0] = fRec35[1] + fSlow660 * fTemp44;
			float fTemp45 = fRec35[1] + fSlow659 * fTemp44;
			fRec36[0] = fRec36[1] + fSlow661 * fTemp45;
			float fTemp46 = ((iSlow501) ? ((iSlow650) ? fTemp33 - fSlow634 * fTemp45 : ((iSlow651) ? fSlow656 * fTemp41 : fSlow653 * fTemp43)) : ((iSlow502) ? fSlow631 * (fSlow631 * fTemp33 + fSlow643 * fTemp40) + fSlow649 * (fRec32[1] + fSlow644 * fTemp40) : ((iSlow503) ? fTemp33 + fSlow632 * fTemp38 + fSlow642 * (fRec30[1] + fSlow636 * fTemp38) : fSlow515 * fTemp34 + fSlow627 * (fSlow630 * fTemp35 + fSlow627 * fTemp36))));
			float fTemp47 = ((iSlow499) ? fTemp46 : ((iSlow499) ? 0.0f : fTemp46));
			float fTemp48 = fTemp47 - fSlow663 * (fSlow497 * fRec37[1] + fSlow663 * (fSlow664 * fRec37[1] + fRec38[1]));
			float fTemp49 = fRec37[1] + fSlow665 * fTemp48;
			fRec37[0] = 2.0f * fTemp49 - fRec37[1];
			float fTemp50 = fRec38[1] + fSlow664 * fTemp49;
			fRec38[0] = 2.0f * fTemp50 - fRec38[1];
			float fTemp51 = fTemp47 - (fSlow673 * fRec39[1] + fRec40[1]);
			fRec39[0] = fRec39[1] + fSlow675 * fTemp51;
			float fTemp52 = fRec39[1] + fSlow674 * fTemp51;
			fRec40[0] = fRec40[1] + fSlow676 * fTemp52;
			float fTemp53 = fTemp47 - (fSlow681 * fRec41[1] + fRec42[1]);
			fRec41[0] = fRec41[1] + fSlow683 * fTemp53;
			float fTemp54 = fRec41[1] + fSlow682 * fTemp53;
			fRec42[0] = fRec42[1] + fSlow684 * fTemp54;
			float fTemp55 = fTemp47 - fSlow694 * (fSlow670 * fRec43[1] + fSlow694 * (fSlow690 * fRec43[1] + fRec44[1]));
			float fTemp56 = fRec43[1] + fSlow693 * fTemp55;
			fRec43[0] = 2.0f * fTemp56 - fRec43[1];
			float fTemp57 = fRec44[1] + fSlow690 * fTemp56;
			fRec44[0] = 2.0f * fTemp57 - fRec44[1];
			float fTemp58 = fTemp47 - (fSlow691 * fRec45[1] + fRec46[1]);
			fRec45[0] = fRec45[1] + fSlow696 * fTemp58;
			float fTemp59 = fRec45[1] + fSlow695 * fTemp58;
			fRec46[0] = fRec46[1] + fSlow697 * fTemp59;
			float fTemp60 = ((iSlow484) ? ((iSlow686) ? fTemp47 - fSlow670 * fTemp59 : ((iSlow687) ? fSlow692 * fTemp55 : fSlow689 * fTemp57)) : ((iSlow485) ? fSlow667 * (fSlow667 * fTemp47 + fSlow679 * fTemp54) + fSlow685 * (fRec42[1] + fSlow680 * fTemp54) : ((iSlow486) ? fTemp47 + fSlow668 * fTemp52 + fSlow678 * (fRec40[1] + fSlow672 * fTemp52) : fSlow498 * fTemp48 + fSlow663 * (fSlow666 * fTemp49 + fSlow663 * fTemp50))));
			float fTemp61 = ((iSlow482) ? fTemp60 : ((iSlow482) ? 0.0f : fTemp60));
			float fTemp62 = fTemp61 - fSlow699 * (fSlow480 * fRec47[1] + fSlow699 * (fSlow700 * fRec47[1] + fRec48[1]));
			float fTemp63 = fRec47[1] + fSlow701 * fTemp62;
			fRec47[0] = 2.0f * fTemp63 - fRec47[1];
			float fTemp64 = fRec48[1] + fSlow700 * fTemp63;
			fRec48[0] = 2.0f * fTemp64 - fRec48[1];
			float fTemp65 = fTemp61 - (fSlow709 * fRec49[1] + fRec50[1]);
			fRec49[0] = fRec49[1] + fSlow711 * fTemp65;
			float fTemp66 = fRec49[1] + fSlow710 * fTemp65;
			fRec50[0] = fRec50[1] + fSlow712 * fTemp66;
			float fTemp67 = fTemp61 - (fSlow717 * fRec51[1] + fRec52[1]);
			fRec51[0] = fRec51[1] + fSlow719 * fTemp67;
			float fTemp68 = fRec51[1] + fSlow718 * fTemp67;
			fRec52[0] = fRec52[1] + fSlow720 * fTemp68;
			float fTemp69 = fTemp61 - fSlow730 * (fSlow706 * fRec53[1] + fSlow730 * (fSlow726 * fRec53[1] + fRec54[1]));
			float fTemp70 = fRec53[1] + fSlow729 * fTemp69;
			fRec53[0] = 2.0f * fTemp70 - fRec53[1];
			float fTemp71 = fRec54[1] + fSlow726 * fTemp70;
			fRec54[0] = 2.0f * fTemp71 - fRec54[1];
			float fTemp72 = fTemp61 - (fSlow727 * fRec55[1] + fRec56[1]);
			fRec55[0] = fRec55[1] + fSlow732 * fTemp72;
			float fTemp73 = fRec55[1] + fSlow731 * fTemp72;
			fRec56[0] = fRec56[1] + fSlow733 * fTemp73;
			float fTemp74 = ((iSlow467) ? ((iSlow722) ? fTemp61 - fSlow706 * fTemp73 : ((iSlow723) ? fSlow728 * fTemp69 : fSlow725 * fTemp71)) : ((iSlow468) ? fSlow703 * (fSlow703 * fTemp61 + fSlow715 * fTemp68) + fSlow721 * (fRec52[1] + fSlow716 * fTemp68) : ((iSlow469) ? fTemp61 + fSlow704 * fTemp66 + fSlow714 * (fRec50[1] + fSlow708 * fTemp66) : fSlow481 * fTemp62 + fSlow699 * (fSlow702 * fTemp63 + fSlow699 * fTemp64))));
			float fTemp75 = ((iSlow465) ? fTemp74 : ((iSlow465) ? 0.0f : fTemp74));
			float fTemp76 = fTemp75 - fSlow735 * (fSlow463 * fRec57[1] + fSlow735 * (fSlow736 * fRec57[1] + fRec58[1]));
			float fTemp77 = fRec57[1] + fSlow737 * fTemp76;
			fRec57[0] = 2.0f * fTemp77 - fRec57[1];
			float fTemp78 = fRec58[1] + fSlow736 * fTemp77;
			fRec58[0] = 2.0f * fTemp78 - fRec58[1];
			float fTemp79 = fTemp75 - (fSlow745 * fRec59[1] + fRec60[1]);
			fRec59[0] = fRec59[1] + fSlow747 * fTemp79;
			float fTemp80 = fRec59[1] + fSlow746 * fTemp79;
			fRec60[0] = fRec60[1] + fSlow748 * fTemp80;
			float fTemp81 = fTemp75 - (fSlow753 * fRec61[1] + fRec62[1]);
			fRec61[0] = fRec61[1] + fSlow755 * fTemp81;
			float fTemp82 = fRec61[1] + fSlow754 * fTemp81;
			fRec62[0] = fRec62[1] + fSlow756 * fTemp82;
			float fTemp83 = fTemp75 - fSlow766 * (fSlow742 * fRec63[1] + fSlow766 * (fSlow762 * fRec63[1] + fRec64[1]));
			float fTemp84 = fRec63[1] + fSlow765 * fTemp83;
			fRec63[0] = 2.0f * fTemp84 - fRec63[1];
			float fTemp85 = fRec64[1] + fSlow762 * fTemp84;
			fRec64[0] = 2.0f * fTemp85 - fRec64[1];
			float fTemp86 = fTemp75 - (fSlow763 * fRec65[1] + fRec66[1]);
			fRec65[0] = fRec65[1] + fSlow768 * fTemp86;
			float fTemp87 = fRec65[1] + fSlow767 * fTemp86;
			fRec66[0] = fRec66[1] + fSlow769 * fTemp87;
			float fTemp88 = ((iSlow450) ? ((iSlow758) ? fTemp75 - fSlow742 * fTemp87 : ((iSlow759) ? fSlow764 * fTemp83 : fSlow761 * fTemp85)) : ((iSlow451) ? fSlow739 * (fSlow739 * fTemp75 + fSlow751 * fTemp82) + fSlow757 * (fRec62[1] + fSlow752 * fTemp82) : ((iSlow452) ? fTemp75 + fSlow740 * fTemp80 + fSlow750 * (fRec60[1] + fSlow744 * fTemp80) : fSlow464 * fTemp76 + fSlow735 * (fSlow738 * fTemp77 + fSlow735 * fTemp78))));
			float fTemp89 = ((iSlow448) ? fTemp88 : ((iSlow448) ? 0.0f : fTemp88));
			float fTemp90 = fTemp89 - fSlow771 * (fSlow446 * fRec67[1] + fSlow771 * (fSlow772 * fRec67[1] + fRec68[1]));
			float fTemp91 = fRec67[1] + fSlow773 * fTemp90;
			fRec67[0] = 2.0f * fTemp91 - fRec67[1];
			float fTemp92 = fRec68[1] + fSlow772 * fTemp91;
			fRec68[0] = 2.0f * fTemp92 - fRec68[1];
			float fTemp93 = fTemp89 - (fSlow781 * fRec69[1] + fRec70[1]);
			fRec69[0] = fRec69[1] + fSlow783 * fTemp93;
			float fTemp94 = fRec69[1] + fSlow782 * fTemp93;
			fRec70[0] = fRec70[1] + fSlow784 * fTemp94;
			float fTemp95 = fTemp89 - (fSlow789 * fRec71[1] + fRec72[1]);
			fRec71[0] = fRec71[1] + fSlow791 * fTemp95;
			float fTemp96 = fRec71[1] + fSlow790 * fTemp95;
			fRec72[0] = fRec72[1] + fSlow792 * fTemp96;
			float fTemp97 = fTemp89 - fSlow802 * (fSlow778 * fRec73[1] + fSlow802 * (fSlow798 * fRec73[1] + fRec74[1]));
			float fTemp98 = fRec73[1] + fSlow801 * fTemp97;
			fRec73[0] = 2.0f * fTemp98 - fRec73[1];
			float fTemp99 = fRec74[1] + fSlow798 * fTemp98;
			fRec74[0] = 2.0f * fTemp99 - fRec74[1];
			float fTemp100 = fTemp89 - (fSlow799 * fRec75[1] + fRec76[1]);
			fRec75[0] = fRec75[1] + fSlow804 * fTemp100;
			float fTemp101 = fRec75[1] + fSlow803 * fTemp100;
			fRec76[0] = fRec76[1] + fSlow805 * fTemp101;
			float fTemp102 = ((iSlow433) ? ((iSlow794) ? fTemp89 - fSlow778 * fTemp101 : ((iSlow795) ? fSlow800 * fTemp97 : fSlow797 * fTemp99)) : ((iSlow434) ? fSlow775 * (fSlow775 * fTemp89 + fSlow787 * fTemp96) + fSlow793 * (fRec72[1] + fSlow788 * fTemp96) : ((iSlow435) ? fTemp89 + fSlow776 * fTemp94 + fSlow786 * (fRec70[1] + fSlow780 * fTemp94) : fSlow447 * fTemp90 + fSlow771 * (fSlow774 * fTemp91 + fSlow771 * fTemp92))));
			float fTemp103 = ((iSlow431) ? fTemp102 : ((iSlow431) ? 0.0f : fTemp102));
			float fTemp104 = fTemp103 - fSlow807 * (fSlow429 * fRec77[1] + fSlow807 * (fSlow808 * fRec77[1] + fRec78[1]));
			float fTemp105 = fRec77[1] + fSlow809 * fTemp104;
			fRec77[0] = 2.0f * fTemp105 - fRec77[1];
			float fTemp106 = fRec78[1] + fSlow808 * fTemp105;
			fRec78[0] = 2.0f * fTemp106 - fRec78[1];
			float fTemp107 = fTemp103 - (fSlow817 * fRec79[1] + fRec80[1]);
			fRec79[0] = fRec79[1] + fSlow819 * fTemp107;
			float fTemp108 = fRec79[1] + fSlow818 * fTemp107;
			fRec80[0] = fRec80[1] + fSlow820 * fTemp108;
			float fTemp109 = fTemp103 - (fSlow825 * fRec81[1] + fRec82[1]);
			fRec81[0] = fRec81[1] + fSlow827 * fTemp109;
			float fTemp110 = fRec81[1] + fSlow826 * fTemp109;
			fRec82[0] = fRec82[1] + fSlow828 * fTemp110;
			float fTemp111 = fTemp103 - fSlow838 * (fSlow814 * fRec83[1] + fSlow838 * (fSlow834 * fRec83[1] + fRec84[1]));
			float fTemp112 = fRec83[1] + fSlow837 * fTemp111;
			fRec83[0] = 2.0f * fTemp112 - fRec83[1];
			float fTemp113 = fRec84[1] + fSlow834 * fTemp112;
			fRec84[0] = 2.0f * fTemp113 - fRec84[1];
			float fTemp114 = fTemp103 - (fSlow835 * fRec85[1] + fRec86[1]);
			fRec85[0] = fRec85[1] + fSlow840 * fTemp114;
			float fTemp115 = fRec85[1] + fSlow839 * fTemp114;
			fRec86[0] = fRec86[1] + fSlow841 * fTemp115;
			float fTemp116 = ((iSlow416) ? ((iSlow830) ? fTemp103 - fSlow814 * fTemp115 : ((iSlow831) ? fSlow836 * fTemp111 : fSlow833 * fTemp113)) : ((iSlow417) ? fSlow811 * (fSlow811 * fTemp103 + fSlow823 * fTemp110) + fSlow829 * (fRec82[1] + fSlow824 * fTemp110) : ((iSlow418) ? fTemp103 + fSlow812 * fTemp108 + fSlow822 * (fRec80[1] + fSlow816 * fTemp108) : fSlow430 * fTemp104 + fSlow807 * (fSlow810 * fTemp105 + fSlow807 * fTemp106))));
			float fTemp117 = ((iSlow414) ? fTemp116 : ((iSlow414) ? 0.0f : fTemp116));
			float fTemp118 = fTemp117 - fSlow843 * (fSlow412 * fRec87[1] + fSlow843 * (fSlow844 * fRec87[1] + fRec88[1]));
			float fTemp119 = fRec87[1] + fSlow845 * fTemp118;
			fRec87[0] = 2.0f * fTemp119 - fRec87[1];
			float fTemp120 = fRec88[1] + fSlow844 * fTemp119;
			fRec88[0] = 2.0f * fTemp120 - fRec88[1];
			float fTemp121 = fTemp117 - (fSlow853 * fRec89[1] + fRec90[1]);
			fRec89[0] = fRec89[1] + fSlow855 * fTemp121;
			float fTemp122 = fRec89[1] + fSlow854 * fTemp121;
			fRec90[0] = fRec90[1] + fSlow856 * fTemp122;
			float fTemp123 = fTemp117 - (fSlow861 * fRec91[1] + fRec92[1]);
			fRec91[0] = fRec91[1] + fSlow863 * fTemp123;
			float fTemp124 = fRec91[1] + fSlow862 * fTemp123;
			fRec92[0] = fRec92[1] + fSlow864 * fTemp124;
			float fTemp125 = fTemp117 - fSlow874 * (fSlow850 * fRec93[1] + fSlow874 * (fSlow870 * fRec93[1] + fRec94[1]));
			float fTemp126 = fRec93[1] + fSlow873 * fTemp125;
			fRec93[0] = 2.0f * fTemp126 - fRec93[1];
			float fTemp127 = fRec94[1] + fSlow870 * fTemp126;
			fRec94[0] = 2.0f * fTemp127 - fRec94[1];
			float fTemp128 = fTemp117 - (fSlow871 * fRec95[1] + fRec96[1]);
			fRec95[0] = fRec95[1] + fSlow876 * fTemp128;
			float fTemp129 = fRec95[1] + fSlow875 * fTemp128;
			fRec96[0] = fRec96[1] + fSlow877 * fTemp129;
			float fTemp130 = ((iSlow399) ? ((iSlow866) ? fTemp117 - fSlow850 * fTemp129 : ((iSlow867) ? fSlow872 * fTemp125 : fSlow869 * fTemp127)) : ((iSlow400) ? fSlow847 * (fSlow847 * fTemp117 + fSlow859 * fTemp124) + fSlow865 * (fRec92[1] + fSlow860 * fTemp124) : ((iSlow401) ? fTemp117 + fSlow848 * fTemp122 + fSlow858 * (fRec90[1] + fSlow852 * fTemp122) : fSlow413 * fTemp118 + fSlow843 * (fSlow846 * fTemp119 + fSlow843 * fTemp120))));
			float fTemp131 = ((iSlow397) ? fTemp130 : ((iSlow397) ? 0.0f : fTemp130));
			float fTemp132 = fTemp131 - fSlow879 * (fSlow395 * fRec97[1] + fSlow879 * (fSlow880 * fRec97[1] + fRec98[1]));
			float fTemp133 = fRec97[1] + fSlow881 * fTemp132;
			fRec97[0] = 2.0f * fTemp133 - fRec97[1];
			float fTemp134 = fRec98[1] + fSlow880 * fTemp133;
			fRec98[0] = 2.0f * fTemp134 - fRec98[1];
			float fTemp135 = fTemp131 - (fSlow889 * fRec99[1] + fRec100[1]);
			fRec99[0] = fRec99[1] + fSlow891 * fTemp135;
			float fTemp136 = fRec99[1] + fSlow890 * fTemp135;
			fRec100[0] = fRec100[1] + fSlow892 * fTemp136;
			float fTemp137 = fTemp131 - (fSlow897 * fRec101[1] + fRec102[1]);
			fRec101[0] = fRec101[1] + fSlow899 * fTemp137;
			float fTemp138 = fRec101[1] + fSlow898 * fTemp137;
			fRec102[0] = fRec102[1] + fSlow900 * fTemp138;
			float fTemp139 = fTemp131 - fSlow910 * (fSlow886 * fRec103[1] + fSlow910 * (fSlow906 * fRec103[1] + fRec104[1]));
			float fTemp140 = fRec103[1] + fSlow909 * fTemp139;
			fRec103[0] = 2.0f * fTemp140 - fRec103[1];
			float fTemp141 = fRec104[1] + fSlow906 * fTemp140;
			fRec104[0] = 2.0f * fTemp141 - fRec104[1];
			float fTemp142 = fTemp131 - (fSlow907 * fRec105[1] + fRec106[1]);
			fRec105[0] = fRec105[1] + fSlow912 * fTemp142;
			float fTemp143 = fRec105[1] + fSlow911 * fTemp142;
			fRec106[0] = fRec106[1] + fSlow913 * fTemp143;
			float fTemp144 = ((iSlow382) ? ((iSlow902) ? fTemp131 - fSlow886 * fTemp143 : ((iSlow903) ? fSlow908 * fTemp139 : fSlow905 * fTemp141)) : ((iSlow383) ? fSlow883 * (fSlow883 * fTemp131 + fSlow895 * fTemp138) + fSlow901 * (fRec102[1] + fSlow896 * fTemp138) : ((iSlow384) ? fTemp131 + fSlow884 * fTemp136 + fSlow894 * (fRec100[1] + fSlow888 * fTemp136) : fSlow396 * fTemp132 + fSlow879 * (fSlow882 * fTemp133 + fSlow879 * fTemp134))));
			float fTemp145 = ((iSlow380) ? fTemp144 : ((iSlow380) ? 0.0f : fTemp144));
			float fTemp146 = fTemp145 - fSlow915 * (fSlow378 * fRec107[1] + fSlow915 * (fSlow916 * fRec107[1] + fRec108[1]));
			float fTemp147 = fRec107[1] + fSlow917 * fTemp146;
			fRec107[0] = 2.0f * fTemp147 - fRec107[1];
			float fTemp148 = fRec108[1] + fSlow916 * fTemp147;
			fRec108[0] = 2.0f * fTemp148 - fRec108[1];
			float fTemp149 = fTemp145 - (fSlow925 * fRec109[1] + fRec110[1]);
			fRec109[0] = fRec109[1] + fSlow927 * fTemp149;
			float fTemp150 = fRec109[1] + fSlow926 * fTemp149;
			fRec110[0] = fRec110[1] + fSlow928 * fTemp150;
			float fTemp151 = fTemp145 - (fSlow933 * fRec111[1] + fRec112[1]);
			fRec111[0] = fRec111[1] + fSlow935 * fTemp151;
			float fTemp152 = fRec111[1] + fSlow934 * fTemp151;
			fRec112[0] = fRec112[1] + fSlow936 * fTemp152;
			float fTemp153 = fTemp145 - fSlow946 * (fSlow922 * fRec113[1] + fSlow946 * (fSlow942 * fRec113[1] + fRec114[1]));
			float fTemp154 = fRec113[1] + fSlow945 * fTemp153;
			fRec113[0] = 2.0f * fTemp154 - fRec113[1];
			float fTemp155 = fRec114[1] + fSlow942 * fTemp154;
			fRec114[0] = 2.0f * fTemp155 - fRec114[1];
			float fTemp156 = fTemp145 - (fSlow943 * fRec115[1] + fRec116[1]);
			fRec115[0] = fRec115[1] + fSlow948 * fTemp156;
			float fTemp157 = fRec115[1] + fSlow947 * fTemp156;
			fRec116[0] = fRec116[1] + fSlow949 * fTemp157;
			float fTemp158 = ((iSlow365) ? ((iSlow938) ? fTemp145 - fSlow922 * fTemp157 : ((iSlow939) ? fSlow944 * fTemp153 : fSlow941 * fTemp155)) : ((iSlow366) ? fSlow919 * (fSlow919 * fTemp145 + fSlow931 * fTemp152) + fSlow937 * (fRec112[1] + fSlow932 * fTemp152) : ((iSlow367) ? fTemp145 + fSlow920 * fTemp150 + fSlow930 * (fRec110[1] + fSlow924 * fTemp150) : fSlow379 * fTemp146 + fSlow915 * (fSlow918 * fTemp147 + fSlow915 * fTemp148))));
			float fTemp159 = ((iSlow363) ? fTemp158 : ((iSlow363) ? 0.0f : fTemp158));
			float fTemp160 = fTemp159 - fSlow951 * (fSlow361 * fRec117[1] + fSlow951 * (fSlow952 * fRec117[1] + fRec118[1]));
			float fTemp161 = fRec117[1] + fSlow953 * fTemp160;
			fRec117[0] = 2.0f * fTemp161 - fRec117[1];
			float fTemp162 = fRec118[1] + fSlow952 * fTemp161;
			fRec118[0] = 2.0f * fTemp162 - fRec118[1];
			float fTemp163 = fTemp159 - (fSlow961 * fRec119[1] + fRec120[1]);
			fRec119[0] = fRec119[1] + fSlow963 * fTemp163;
			float fTemp164 = fRec119[1] + fSlow962 * fTemp163;
			fRec120[0] = fRec120[1] + fSlow964 * fTemp164;
			float fTemp165 = fTemp159 - (fSlow969 * fRec121[1] + fRec122[1]);
			fRec121[0] = fRec121[1] + fSlow971 * fTemp165;
			float fTemp166 = fRec121[1] + fSlow970 * fTemp165;
			fRec122[0] = fRec122[1] + fSlow972 * fTemp166;
			float fTemp167 = fTemp159 - fSlow982 * (fSlow958 * fRec123[1] + fSlow982 * (fSlow978 * fRec123[1] + fRec124[1]));
			float fTemp168 = fRec123[1] + fSlow981 * fTemp167;
			fRec123[0] = 2.0f * fTemp168 - fRec123[1];
			float fTemp169 = fRec124[1] + fSlow978 * fTemp168;
			fRec124[0] = 2.0f * fTemp169 - fRec124[1];
			float fTemp170 = fTemp159 - (fSlow979 * fRec125[1] + fRec126[1]);
			fRec125[0] = fRec125[1] + fSlow984 * fTemp170;
			float fTemp171 = fRec125[1] + fSlow983 * fTemp170;
			fRec126[0] = fRec126[1] + fSlow985 * fTemp171;
			float fTemp172 = ((iSlow348) ? ((iSlow974) ? fTemp159 - fSlow958 * fTemp171 : ((iSlow975) ? fSlow980 * fTemp167 : fSlow977 * fTemp169)) : ((iSlow349) ? fSlow955 * (fSlow955 * fTemp159 + fSlow967 * fTemp166) + fSlow973 * (fRec122[1] + fSlow968 * fTemp166) : ((iSlow350) ? fTemp159 + fSlow956 * fTemp164 + fSlow966 * (fRec120[1] + fSlow960 * fTemp164) : fSlow362 * fTemp160 + fSlow951 * (fSlow954 * fTemp161 + fSlow951 * fTemp162))));
			float fTemp173 = ((iSlow346) ? fTemp172 : ((iSlow346) ? 0.0f : fTemp172));
			float fTemp174 = fTemp173 - fSlow987 * (fSlow344 * fRec127[1] + fSlow987 * (fSlow988 * fRec127[1] + fRec128[1]));
			float fTemp175 = fRec127[1] + fSlow989 * fTemp174;
			fRec127[0] = 2.0f * fTemp175 - fRec127[1];
			float fTemp176 = fRec128[1] + fSlow988 * fTemp175;
			fRec128[0] = 2.0f * fTemp176 - fRec128[1];
			float fTemp177 = fTemp173 - (fSlow997 * fRec129[1] + fRec130[1]);
			fRec129[0] = fRec129[1] + fSlow999 * fTemp177;
			float fTemp178 = fRec129[1] + fSlow998 * fTemp177;
			fRec130[0] = fRec130[1] + fSlow1000 * fTemp178;
			float fTemp179 = fTemp173 - (fSlow1005 * fRec131[1] + fRec132[1]);
			fRec131[0] = fRec131[1] + fSlow1007 * fTemp179;
			float fTemp180 = fRec131[1] + fSlow1006 * fTemp179;
			fRec132[0] = fRec132[1] + fSlow1008 * fTemp180;
			float fTemp181 = fTemp173 - fSlow1018 * (fSlow994 * fRec133[1] + fSlow1018 * (fSlow1014 * fRec133[1] + fRec134[1]));
			float fTemp182 = fRec133[1] + fSlow1017 * fTemp181;
			fRec133[0] = 2.0f * fTemp182 - fRec133[1];
			float fTemp183 = fRec134[1] + fSlow1014 * fTemp182;
			fRec134[0] = 2.0f * fTemp183 - fRec134[1];
			float fTemp184 = fTemp173 - (fSlow1015 * fRec135[1] + fRec136[1]);
			fRec135[0] = fRec135[1] + fSlow1020 * fTemp184;
			float fTemp185 = fRec135[1] + fSlow1019 * fTemp184;
			fRec136[0] = fRec136[1] + fSlow1021 * fTemp185;
			float fTemp186 = ((iSlow331) ? ((iSlow1010) ? fTemp173 - fSlow994 * fTemp185 : ((iSlow1011) ? fSlow1016 * fTemp181 : fSlow1013 * fTemp183)) : ((iSlow332) ? fSlow991 * (fSlow991 * fTemp173 + fSlow1003 * fTemp180) + fSlow1009 * (fRec132[1] + fSlow1004 * fTemp180) : ((iSlow333) ? fTemp173 + fSlow992 * fTemp178 + fSlow1002 * (fRec130[1] + fSlow996 * fTemp178) : fSlow345 * fTemp174 + fSlow987 * (fSlow990 * fTemp175 + fSlow987 * fTemp176))));
			float fTemp187 = ((iSlow329) ? fTemp186 : ((iSlow329) ? 0.0f : fTemp186));
			float fTemp188 = fTemp187 - fSlow1023 * (fSlow327 * fRec137[1] + fSlow1023 * (fSlow1024 * fRec137[1] + fRec138[1]));
			float fTemp189 = fRec137[1] + fSlow1025 * fTemp188;
			fRec137[0] = 2.0f * fTemp189 - fRec137[1];
			float fTemp190 = fRec138[1] + fSlow1024 * fTemp189;
			fRec138[0] = 2.0f * fTemp190 - fRec138[1];
			float fTemp191 = fTemp187 - (fSlow1033 * fRec139[1] + fRec140[1]);
			fRec139[0] = fRec139[1] + fSlow1035 * fTemp191;
			float fTemp192 = fRec139[1] + fSlow1034 * fTemp191;
			fRec140[0] = fRec140[1] + fSlow1036 * fTemp192;
			float fTemp193 = fTemp187 - (fSlow1041 * fRec141[1] + fRec142[1]);
			fRec141[0] = fRec141[1] + fSlow1043 * fTemp193;
			float fTemp194 = fRec141[1] + fSlow1042 * fTemp193;
			fRec142[0] = fRec142[1] + fSlow1044 * fTemp194;
			float fTemp195 = fTemp187 - fSlow1054 * (fSlow1030 * fRec143[1] + fSlow1054 * (fSlow1050 * fRec143[1] + fRec144[1]));
			float fTemp196 = fRec143[1] + fSlow1053 * fTemp195;
			fRec143[0] = 2.0f * fTemp196 - fRec143[1];
			float fTemp197 = fRec144[1] + fSlow1050 * fTemp196;
			fRec144[0] = 2.0f * fTemp197 - fRec144[1];
			float fTemp198 = fTemp187 - (fSlow1051 * fRec145[1] + fRec146[1]);
			fRec145[0] = fRec145[1] + fSlow1056 * fTemp198;
			float fTemp199 = fRec145[1] + fSlow1055 * fTemp198;
			fRec146[0] = fRec146[1] + fSlow1057 * fTemp199;
			float fTemp200 = ((iSlow314) ? ((iSlow1046) ? fTemp187 - fSlow1030 * fTemp199 : ((iSlow1047) ? fSlow1052 * fTemp195 : fSlow1049 * fTemp197)) : ((iSlow315) ? fSlow1027 * (fSlow1027 * fTemp187 + fSlow1039 * fTemp194) + fSlow1045 * (fRec142[1] + fSlow1040 * fTemp194) : ((iSlow316) ? fTemp187 + fSlow1028 * fTemp192 + fSlow1038 * (fRec140[1] + fSlow1032 * fTemp192) : fSlow328 * fTemp188 + fSlow1023 * (fSlow1026 * fTemp189 + fSlow1023 * fTemp190))));
			float fTemp201 = ((iSlow312) ? fTemp200 : ((iSlow312) ? 0.0f : fTemp200));
			float fTemp202 = fTemp201 - fSlow1059 * (fSlow310 * fRec147[1] + fSlow1059 * (fSlow1060 * fRec147[1] + fRec148[1]));
			float fTemp203 = fRec147[1] + fSlow1061 * fTemp202;
			fRec147[0] = 2.0f * fTemp203 - fRec147[1];
			float fTemp204 = fRec148[1] + fSlow1060 * fTemp203;
			fRec148[0] = 2.0f * fTemp204 - fRec148[1];
			float fTemp205 = fTemp201 - (fSlow1069 * fRec149[1] + fRec150[1]);
			fRec149[0] = fRec149[1] + fSlow1071 * fTemp205;
			float fTemp206 = fRec149[1] + fSlow1070 * fTemp205;
			fRec150[0] = fRec150[1] + fSlow1072 * fTemp206;
			float fTemp207 = fTemp201 - (fSlow1077 * fRec151[1] + fRec152[1]);
			fRec151[0] = fRec151[1] + fSlow1079 * fTemp207;
			float fTemp208 = fRec151[1] + fSlow1078 * fTemp207;
			fRec152[0] = fRec152[1] + fSlow1080 * fTemp208;
			float fTemp209 = fTemp201 - fSlow1090 * (fSlow1066 * fRec153[1] + fSlow1090 * (fSlow1086 * fRec153[1] + fRec154[1]));
			float fTemp210 = fRec153[1] + fSlow1089 * fTemp209;
			fRec153[0] = 2.0f * fTemp210 - fRec153[1];
			float fTemp211 = fRec154[1] + fSlow1086 * fTemp210;
			fRec154[0] = 2.0f * fTemp211 - fRec154[1];
			float fTemp212 = fTemp201 - (fSlow1087 * fRec155[1] + fRec156[1]);
			fRec155[0] = fRec155[1] + fSlow1092 * fTemp212;
			float fTemp213 = fRec155[1] + fSlow1091 * fTemp212;
			fRec156[0] = fRec156[1] + fSlow1093 * fTemp213;
			float fTemp214 = ((iSlow297) ? ((iSlow1082) ? fTemp201 - fSlow1066 * fTemp213 : ((iSlow1083) ? fSlow1088 * fTemp209 : fSlow1085 * fTemp211)) : ((iSlow298) ? fSlow1063 * (fSlow1063 * fTemp201 + fSlow1075 * fTemp208) + fSlow1081 * (fRec152[1] + fSlow1076 * fTemp208) : ((iSlow299) ? fTemp201 + fSlow1064 * fTemp206 + fSlow1074 * (fRec150[1] + fSlow1068 * fTemp206) : fSlow311 * fTemp202 + fSlow1059 * (fSlow1062 * fTemp203 + fSlow1059 * fTemp204))));
			float fTemp215 = ((iSlow295) ? fTemp214 : ((iSlow295) ? 0.0f : fTemp214));
			float fTemp216 = fTemp215 - fSlow1095 * (fSlow293 * fRec157[1] + fSlow1095 * (fSlow1096 * fRec157[1] + fRec158[1]));
			float fTemp217 = fRec157[1] + fSlow1097 * fTemp216;
			fRec157[0] = 2.0f * fTemp217 - fRec157[1];
			float fTemp218 = fRec158[1] + fSlow1096 * fTemp217;
			fRec158[0] = 2.0f * fTemp218 - fRec158[1];
			float fTemp219 = fTemp215 - (fSlow1105 * fRec159[1] + fRec160[1]);
			fRec159[0] = fRec159[1] + fSlow1107 * fTemp219;
			float fTemp220 = fRec159[1] + fSlow1106 * fTemp219;
			fRec160[0] = fRec160[1] + fSlow1108 * fTemp220;
			float fTemp221 = fTemp215 - (fSlow1113 * fRec161[1] + fRec162[1]);
			fRec161[0] = fRec161[1] + fSlow1115 * fTemp221;
			float fTemp222 = fRec161[1] + fSlow1114 * fTemp221;
			fRec162[0] = fRec162[1] + fSlow1116 * fTemp222;
			float fTemp223 = fTemp215 - fSlow1126 * (fSlow1102 * fRec163[1] + fSlow1126 * (fSlow1122 * fRec163[1] + fRec164[1]));
			float fTemp224 = fRec163[1] + fSlow1125 * fTemp223;
			fRec163[0] = 2.0f * fTemp224 - fRec163[1];
			float fTemp225 = fRec164[1] + fSlow1122 * fTemp224;
			fRec164[0] = 2.0f * fTemp225 - fRec164[1];
			float fTemp226 = fTemp215 - (fSlow1123 * fRec165[1] + fRec166[1]);
			fRec165[0] = fRec165[1] + fSlow1128 * fTemp226;
			float fTemp227 = fRec165[1] + fSlow1127 * fTemp226;
			fRec166[0] = fRec166[1] + fSlow1129 * fTemp227;
			float fTemp228 = ((iSlow280) ? ((iSlow1118) ? fTemp215 - fSlow1102 * fTemp227 : ((iSlow1119) ? fSlow1124 * fTemp223 : fSlow1121 * fTemp225)) : ((iSlow281) ? fSlow1099 * (fSlow1099 * fTemp215 + fSlow1111 * fTemp222) + fSlow1117 * (fRec162[1] + fSlow1112 * fTemp222) : ((iSlow282) ? fTemp215 + fSlow1100 * fTemp220 + fSlow1110 * (fRec160[1] + fSlow1104 * fTemp220) : fSlow294 * fTemp216 + fSlow1095 * (fSlow1098 * fTemp217 + fSlow1095 * fTemp218))));
			float fTemp229 = ((iSlow278) ? fTemp228 : ((iSlow278) ? 0.0f : fTemp228));
			float fTemp230 = fTemp229 - fSlow1131 * (fSlow276 * fRec167[1] + fSlow1131 * (fSlow1132 * fRec167[1] + fRec168[1]));
			float fTemp231 = fRec167[1] + fSlow1133 * fTemp230;
			fRec167[0] = 2.0f * fTemp231 - fRec167[1];
			float fTemp232 = fRec168[1] + fSlow1132 * fTemp231;
			fRec168[0] = 2.0f * fTemp232 - fRec168[1];
			float fTemp233 = fTemp229 - (fSlow1141 * fRec169[1] + fRec170[1]);
			fRec169[0] = fRec169[1] + fSlow1143 * fTemp233;
			float fTemp234 = fRec169[1] + fSlow1142 * fTemp233;
			fRec170[0] = fRec170[1] + fSlow1144 * fTemp234;
			float fTemp235 = fTemp229 - (fSlow1149 * fRec171[1] + fRec172[1]);
			fRec171[0] = fRec171[1] + fSlow1151 * fTemp235;
			float fTemp236 = fRec171[1] + fSlow1150 * fTemp235;
			fRec172[0] = fRec172[1] + fSlow1152 * fTemp236;
			float fTemp237 = fTemp229 - fSlow1162 * (fSlow1138 * fRec173[1] + fSlow1162 * (fSlow1158 * fRec173[1] + fRec174[1]));
			float fTemp238 = fRec173[1] + fSlow1161 * fTemp237;
			fRec173[0] = 2.0f * fTemp238 - fRec173[1];
			float fTemp239 = fRec174[1] + fSlow1158 * fTemp238;
			fRec174[0] = 2.0f * fTemp239 - fRec174[1];
			float fTemp240 = fTemp229 - (fSlow1159 * fRec175[1] + fRec176[1]);
			fRec175[0] = fRec175[1] + fSlow1164 * fTemp240;
			float fTemp241 = fRec175[1] + fSlow1163 * fTemp240;
			fRec176[0] = fRec176[1] + fSlow1165 * fTemp241;
			float fTemp242 = ((iSlow263) ? ((iSlow1154) ? fTemp229 - fSlow1138 * fTemp241 : ((iSlow1155) ? fSlow1160 * fTemp237 : fSlow1157 * fTemp239)) : ((iSlow264) ? fSlow1135 * (fSlow1135 * fTemp229 + fSlow1147 * fTemp236) + fSlow1153 * (fRec172[1] + fSlow1148 * fTemp236) : ((iSlow265) ? fTemp229 + fSlow1136 * fTemp234 + fSlow1146 * (fRec170[1] + fSlow1140 * fTemp234) : fSlow277 * fTemp230 + fSlow1131 * (fSlow1134 * fTemp231 + fSlow1131 * fTemp232))));
			float fTemp243 = ((iSlow261) ? fTemp242 : ((iSlow261) ? 0.0f : fTemp242));
			float fTemp244 = fTemp243 - fSlow1167 * (fSlow259 * fRec177[1] + fSlow1167 * (fSlow1168 * fRec177[1] + fRec178[1]));
			float fTemp245 = fRec177[1] + fSlow1169 * fTemp244;
			fRec177[0] = 2.0f * fTemp245 - fRec177[1];
			float fTemp246 = fRec178[1] + fSlow1168 * fTemp245;
			fRec178[0] = 2.0f * fTemp246 - fRec178[1];
			float fTemp247 = fTemp243 - (fSlow1177 * fRec179[1] + fRec180[1]);
			fRec179[0] = fRec179[1] + fSlow1179 * fTemp247;
			float fTemp248 = fRec179[1] + fSlow1178 * fTemp247;
			fRec180[0] = fRec180[1] + fSlow1180 * fTemp248;
			float fTemp249 = fTemp243 - (fSlow1185 * fRec181[1] + fRec182[1]);
			fRec181[0] = fRec181[1] + fSlow1187 * fTemp249;
			float fTemp250 = fRec181[1] + fSlow1186 * fTemp249;
			fRec182[0] = fRec182[1] + fSlow1188 * fTemp250;
			float fTemp251 = fTemp243 - fSlow1198 * (fSlow1174 * fRec183[1] + fSlow1198 * (fSlow1194 * fRec183[1] + fRec184[1]));
			float fTemp252 = fRec183[1] + fSlow1197 * fTemp251;
			fRec183[0] = 2.0f * fTemp252 - fRec183[1];
			float fTemp253 = fRec184[1] + fSlow1194 * fTemp252;
			fRec184[0] = 2.0f * fTemp253 - fRec184[1];
			float fTemp254 = fTemp243 - (fSlow1195 * fRec185[1] + fRec186[1]);
			fRec185[0] = fRec185[1] + fSlow1200 * fTemp254;
			float fTemp255 = fRec185[1] + fSlow1199 * fTemp254;
			fRec186[0] = fRec186[1] + fSlow1201 * fTemp255;
			float fTemp256 = ((iSlow246) ? ((iSlow1190) ? fTemp243 - fSlow1174 * fTemp255 : ((iSlow1191) ? fSlow1196 * fTemp251 : fSlow1193 * fTemp253)) : ((iSlow247) ? fSlow1171 * (fSlow1171 * fTemp243 + fSlow1183 * fTemp250) + fSlow1189 * (fRec182[1] + fSlow1184 * fTemp250) : ((iSlow248) ? fTemp243 + fSlow1172 * fTemp248 + fSlow1182 * (fRec180[1] + fSlow1176 * fTemp248) : fSlow260 * fTemp244 + fSlow1167 * (fSlow1170 * fTemp245 + fSlow1167 * fTemp246))));
			float fTemp257 = ((iSlow244) ? fTemp256 : ((iSlow244) ? 0.0f : fTemp256));
			float fTemp258 = fTemp257 - fSlow1203 * (fSlow242 * fRec187[1] + fSlow1203 * (fSlow1204 * fRec187[1] + fRec188[1]));
			float fTemp259 = fRec187[1] + fSlow1205 * fTemp258;
			fRec187[0] = 2.0f * fTemp259 - fRec187[1];
			float fTemp260 = fRec188[1] + fSlow1204 * fTemp259;
			fRec188[0] = 2.0f * fTemp260 - fRec188[1];
			float fTemp261 = fTemp257 - (fSlow1213 * fRec189[1] + fRec190[1]);
			fRec189[0] = fRec189[1] + fSlow1215 * fTemp261;
			float fTemp262 = fRec189[1] + fSlow1214 * fTemp261;
			fRec190[0] = fRec190[1] + fSlow1216 * fTemp262;
			float fTemp263 = fTemp257 - (fSlow1221 * fRec191[1] + fRec192[1]);
			fRec191[0] = fRec191[1] + fSlow1223 * fTemp263;
			float fTemp264 = fRec191[1] + fSlow1222 * fTemp263;
			fRec192[0] = fRec192[1] + fSlow1224 * fTemp264;
			float fTemp265 = fTemp257 - fSlow1234 * (fSlow1210 * fRec193[1] + fSlow1234 * (fSlow1230 * fRec193[1] + fRec194[1]));
			float fTemp266 = fRec193[1] + fSlow1233 * fTemp265;
			fRec193[0] = 2.0f * fTemp266 - fRec193[1];
			float fTemp267 = fRec194[1] + fSlow1230 * fTemp266;
			fRec194[0] = 2.0f * fTemp267 - fRec194[1];
			float fTemp268 = fTemp257 - (fSlow1231 * fRec195[1] + fRec196[1]);
			fRec195[0] = fRec195[1] + fSlow1236 * fTemp268;
			float fTemp269 = fRec195[1] + fSlow1235 * fTemp268;
			fRec196[0] = fRec196[1] + fSlow1237 * fTemp269;
			float fTemp270 = ((iSlow229) ? ((iSlow1226) ? fTemp257 - fSlow1210 * fTemp269 : ((iSlow1227) ? fSlow1232 * fTemp265 : fSlow1229 * fTemp267)) : ((iSlow230) ? fSlow1207 * (fSlow1207 * fTemp257 + fSlow1219 * fTemp264) + fSlow1225 * (fRec192[1] + fSlow1220 * fTemp264) : ((iSlow231) ? fTemp257 + fSlow1208 * fTemp262 + fSlow1218 * (fRec190[1] + fSlow1212 * fTemp262) : fSlow243 * fTemp258 + fSlow1203 * (fSlow1206 * fTemp259 + fSlow1203 * fTemp260))));
			float fTemp271 = ((iSlow227) ? fTemp270 : ((iSlow227) ? 0.0f : fTemp270));
			float fTemp272 = fTemp271 - fSlow1239 * (fSlow225 * fRec197[1] + fSlow1239 * (fSlow1240 * fRec197[1] + fRec198[1]));
			float fTemp273 = fRec197[1] + fSlow1241 * fTemp272;
			fRec197[0] = 2.0f * fTemp273 - fRec197[1];
			float fTemp274 = fRec198[1] + fSlow1240 * fTemp273;
			fRec198[0] = 2.0f * fTemp274 - fRec198[1];
			float fTemp275 = fTemp271 - (fSlow1249 * fRec199[1] + fRec200[1]);
			fRec199[0] = fRec199[1] + fSlow1251 * fTemp275;
			float fTemp276 = fRec199[1] + fSlow1250 * fTemp275;
			fRec200[0] = fRec200[1] + fSlow1252 * fTemp276;
			float fTemp277 = fTemp271 - (fSlow1257 * fRec201[1] + fRec202[1]);
			fRec201[0] = fRec201[1] + fSlow1259 * fTemp277;
			float fTemp278 = fRec201[1] + fSlow1258 * fTemp277;
			fRec202[0] = fRec202[1] + fSlow1260 * fTemp278;
			float fTemp279 = fTemp271 - fSlow1270 * (fSlow1246 * fRec203[1] + fSlow1270 * (fSlow1266 * fRec203[1] + fRec204[1]));
			float fTemp280 = fRec203[1] + fSlow1269 * fTemp279;
			fRec203[0] = 2.0f * fTemp280 - fRec203[1];
			float fTemp281 = fRec204[1] + fSlow1266 * fTemp280;
			fRec204[0] = 2.0f * fTemp281 - fRec204[1];
			float fTemp282 = fTemp271 - (fSlow1267 * fRec205[1] + fRec206[1]);
			fRec205[0] = fRec205[1] + fSlow1272 * fTemp282;
			float fTemp283 = fRec205[1] + fSlow1271 * fTemp282;
			fRec206[0] = fRec206[1] + fSlow1273 * fTemp283;
			float fTemp284 = ((iSlow212) ? ((iSlow1262) ? fTemp271 - fSlow1246 * fTemp283 : ((iSlow1263) ? fSlow1268 * fTemp279 : fSlow1265 * fTemp281)) : ((iSlow213) ? fSlow1243 * (fSlow1243 * fTemp271 + fSlow1255 * fTemp278) + fSlow1261 * (fRec202[1] + fSlow1256 * fTemp278) : ((iSlow214) ? fTemp271 + fSlow1244 * fTemp276 + fSlow1254 * (fRec200[1] + fSlow1248 * fTemp276) : fSlow226 * fTemp272 + fSlow1239 * (fSlow1242 * fTemp273 + fSlow1239 * fTemp274))));
			float fTemp285 = ((iSlow210) ? fTemp284 : ((iSlow210) ? 0.0f : fTemp284));
			float fTemp286 = fTemp285 - fSlow1275 * (fSlow208 * fRec207[1] + fSlow1275 * (fSlow1276 * fRec207[1] + fRec208[1]));
			float fTemp287 = fRec207[1] + fSlow1277 * fTemp286;
			fRec207[0] = 2.0f * fTemp287 - fRec207[1];
			float fTemp288 = fRec208[1] + fSlow1276 * fTemp287;
			fRec208[0] = 2.0f * fTemp288 - fRec208[1];
			float fTemp289 = fTemp285 - (fSlow1285 * fRec209[1] + fRec210[1]);
			fRec209[0] = fRec209[1] + fSlow1287 * fTemp289;
			float fTemp290 = fRec209[1] + fSlow1286 * fTemp289;
			fRec210[0] = fRec210[1] + fSlow1288 * fTemp290;
			float fTemp291 = fTemp285 - (fSlow1293 * fRec211[1] + fRec212[1]);
			fRec211[0] = fRec211[1] + fSlow1295 * fTemp291;
			float fTemp292 = fRec211[1] + fSlow1294 * fTemp291;
			fRec212[0] = fRec212[1] + fSlow1296 * fTemp292;
			float fTemp293 = fTemp285 - fSlow1306 * (fSlow1282 * fRec213[1] + fSlow1306 * (fSlow1302 * fRec213[1] + fRec214[1]));
			float fTemp294 = fRec213[1] + fSlow1305 * fTemp293;
			fRec213[0] = 2.0f * fTemp294 - fRec213[1];
			float fTemp295 = fRec214[1] + fSlow1302 * fTemp294;
			fRec214[0] = 2.0f * fTemp295 - fRec214[1];
			float fTemp296 = fTemp285 - (fSlow1303 * fRec215[1] + fRec216[1]);
			fRec215[0] = fRec215[1] + fSlow1308 * fTemp296;
			float fTemp297 = fRec215[1] + fSlow1307 * fTemp296;
			fRec216[0] = fRec216[1] + fSlow1309 * fTemp297;
			float fTemp298 = ((iSlow195) ? ((iSlow1298) ? fTemp285 - fSlow1282 * fTemp297 : ((iSlow1299) ? fSlow1304 * fTemp293 : fSlow1301 * fTemp295)) : ((iSlow196) ? fSlow1279 * (fSlow1279 * fTemp285 + fSlow1291 * fTemp292) + fSlow1297 * (fRec212[1] + fSlow1292 * fTemp292) : ((iSlow197) ? fTemp285 + fSlow1280 * fTemp290 + fSlow1290 * (fRec210[1] + fSlow1284 * fTemp290) : fSlow209 * fTemp286 + fSlow1275 * (fSlow1278 * fTemp287 + fSlow1275 * fTemp288))));
			float fTemp299 = ((iSlow193) ? fTemp298 : ((iSlow193) ? 0.0f : fTemp298));
			float fTemp300 = fTemp299 - fSlow1311 * (fSlow191 * fRec217[1] + fSlow1311 * (fSlow1312 * fRec217[1] + fRec218[1]));
			float fTemp301 = fRec217[1] + fSlow1313 * fTemp300;
			fRec217[0] = 2.0f * fTemp301 - fRec217[1];
			float fTemp302 = fRec218[1] + fSlow1312 * fTemp301;
			fRec218[0] = 2.0f * fTemp302 - fRec218[1];
			float fTemp303 = fTemp299 - (fSlow1321 * fRec219[1] + fRec220[1]);
			fRec219[0] = fRec219[1] + fSlow1323 * fTemp303;
			float fTemp304 = fRec219[1] + fSlow1322 * fTemp303;
			fRec220[0] = fRec220[1] + fSlow1324 * fTemp304;
			float fTemp305 = fTemp299 - (fSlow1329 * fRec221[1] + fRec222[1]);
			fRec221[0] = fRec221[1] + fSlow1331 * fTemp305;
			float fTemp306 = fRec221[1] + fSlow1330 * fTemp305;
			fRec222[0] = fRec222[1] + fSlow1332 * fTemp306;
			float fTemp307 = fTemp299 - fSlow1342 * (fSlow1318 * fRec223[1] + fSlow1342 * (fSlow1338 * fRec223[1] + fRec224[1]));
			float fTemp308 = fRec223[1] + fSlow1341 * fTemp307;
			fRec223[0] = 2.0f * fTemp308 - fRec223[1];
			float fTemp309 = fRec224[1] + fSlow1338 * fTemp308;
			fRec224[0] = 2.0f * fTemp309 - fRec224[1];
			float fTemp310 = fTemp299 - (fSlow1339 * fRec225[1] + fRec226[1]);
			fRec225[0] = fRec225[1] + fSlow1344 * fTemp310;
			float fTemp311 = fRec225[1] + fSlow1343 * fTemp310;
			fRec226[0] = fRec226[1] + fSlow1345 * fTemp311;
			float fTemp312 = ((iSlow178) ? ((iSlow1334) ? fTemp299 - fSlow1318 * fTemp311 : ((iSlow1335) ? fSlow1340 * fTemp307 : fSlow1337 * fTemp309)) : ((iSlow179) ? fSlow1315 * (fSlow1315 * fTemp299 + fSlow1327 * fTemp306) + fSlow1333 * (fRec222[1] + fSlow1328 * fTemp306) : ((iSlow180) ? fTemp299 + fSlow1316 * fTemp304 + fSlow1326 * (fRec220[1] + fSlow1320 * fTemp304) : fSlow192 * fTemp300 + fSlow1311 * (fSlow1314 * fTemp301 + fSlow1311 * fTemp302))));
			float fTemp313 = ((iSlow176) ? fTemp312 : ((iSlow176) ? 0.0f : fTemp312));
			float fTemp314 = fTemp313 - fSlow1347 * (fSlow174 * fRec227[1] + fSlow1347 * (fSlow1348 * fRec227[1] + fRec228[1]));
			float fTemp315 = fRec227[1] + fSlow1349 * fTemp314;
			fRec227[0] = 2.0f * fTemp315 - fRec227[1];
			float fTemp316 = fRec228[1] + fSlow1348 * fTemp315;
			fRec228[0] = 2.0f * fTemp316 - fRec228[1];
			float fTemp317 = fTemp313 - (fSlow1357 * fRec229[1] + fRec230[1]);
			fRec229[0] = fRec229[1] + fSlow1359 * fTemp317;
			float fTemp318 = fRec229[1] + fSlow1358 * fTemp317;
			fRec230[0] = fRec230[1] + fSlow1360 * fTemp318;
			float fTemp319 = fTemp313 - (fSlow1365 * fRec231[1] + fRec232[1]);
			fRec231[0] = fRec231[1] + fSlow1367 * fTemp319;
			float fTemp320 = fRec231[1] + fSlow1366 * fTemp319;
			fRec232[0] = fRec232[1] + fSlow1368 * fTemp320;
			float fTemp321 = fTemp313 - fSlow1378 * (fSlow1354 * fRec233[1] + fSlow1378 * (fSlow1374 * fRec233[1] + fRec234[1]));
			float fTemp322 = fRec233[1] + fSlow1377 * fTemp321;
			fRec233[0] = 2.0f * fTemp322 - fRec233[1];
			float fTemp323 = fRec234[1] + fSlow1374 * fTemp322;
			fRec234[0] = 2.0f * fTemp323 - fRec234[1];
			float fTemp324 = fTemp313 - (fSlow1375 * fRec235[1] + fRec236[1]);
			fRec235[0] = fRec235[1] + fSlow1380 * fTemp324;
			float fTemp325 = fRec235[1] + fSlow1379 * fTemp324;
			fRec236[0] = fRec236[1] + fSlow1381 * fTemp325;
			float fTemp326 = ((iSlow161) ? ((iSlow1370) ? fTemp313 - fSlow1354 * fTemp325 : ((iSlow1371) ? fSlow1376 * fTemp321 : fSlow1373 * fTemp323)) : ((iSlow162) ? fSlow1351 * (fSlow1351 * fTemp313 + fSlow1363 * fTemp320) + fSlow1369 * (fRec232[1] + fSlow1364 * fTemp320) : ((iSlow163) ? fTemp313 + fSlow1352 * fTemp318 + fSlow1362 * (fRec230[1] + fSlow1356 * fTemp318) : fSlow175 * fTemp314 + fSlow1347 * (fSlow1350 * fTemp315 + fSlow1347 * fTemp316))));
			float fTemp327 = ((iSlow159) ? fTemp326 : ((iSlow159) ? 0.0f : fTemp326));
			float fTemp328 = fTemp327 - fSlow1383 * (fSlow157 * fRec237[1] + fSlow1383 * (fSlow1384 * fRec237[1] + fRec238[1]));
			float fTemp329 = fRec237[1] + fSlow1385 * fTemp328;
			fRec237[0] = 2.0f * fTemp329 - fRec237[1];
			float fTemp330 = fRec238[1] + fSlow1384 * fTemp329;
			fRec238[0] = 2.0f * fTemp330 - fRec238[1];
			float fTemp331 = fTemp327 - (fSlow1393 * fRec239[1] + fRec240[1]);
			fRec239[0] = fRec239[1] + fSlow1395 * fTemp331;
			float fTemp332 = fRec239[1] + fSlow1394 * fTemp331;
			fRec240[0] = fRec240[1] + fSlow1396 * fTemp332;
			float fTemp333 = fTemp327 - (fSlow1401 * fRec241[1] + fRec242[1]);
			fRec241[0] = fRec241[1] + fSlow1403 * fTemp333;
			float fTemp334 = fRec241[1] + fSlow1402 * fTemp333;
			fRec242[0] = fRec242[1] + fSlow1404 * fTemp334;
			float fTemp335 = fTemp327 - fSlow1414 * (fSlow1390 * fRec243[1] + fSlow1414 * (fSlow1410 * fRec243[1] + fRec244[1]));
			float fTemp336 = fRec243[1] + fSlow1413 * fTemp335;
			fRec243[0] = 2.0f * fTemp336 - fRec243[1];
			float fTemp337 = fRec244[1] + fSlow1410 * fTemp336;
			fRec244[0] = 2.0f * fTemp337 - fRec244[1];
			float fTemp338 = fTemp327 - (fSlow1411 * fRec245[1] + fRec246[1]);
			fRec245[0] = fRec245[1] + fSlow1416 * fTemp338;
			float fTemp339 = fRec245[1] + fSlow1415 * fTemp338;
			fRec246[0] = fRec246[1] + fSlow1417 * fTemp339;
			float fTemp340 = ((iSlow144) ? ((iSlow1406) ? fTemp327 - fSlow1390 * fTemp339 : ((iSlow1407) ? fSlow1412 * fTemp335 : fSlow1409 * fTemp337)) : ((iSlow145) ? fSlow1387 * (fSlow1387 * fTemp327 + fSlow1399 * fTemp334) + fSlow1405 * (fRec242[1] + fSlow1400 * fTemp334) : ((iSlow146) ? fTemp327 + fSlow1388 * fTemp332 + fSlow1398 * (fRec240[1] + fSlow1392 * fTemp332) : fSlow158 * fTemp328 + fSlow1383 * (fSlow1386 * fTemp329 + fSlow1383 * fTemp330))));
			float fTemp341 = ((iSlow142) ? fTemp340 : ((iSlow142) ? 0.0f : fTemp340));
			float fTemp342 = fTemp341 - fSlow1419 * (fSlow140 * fRec247[1] + fSlow1419 * (fSlow1420 * fRec247[1] + fRec248[1]));
			float fTemp343 = fRec247[1] + fSlow1421 * fTemp342;
			fRec247[0] = 2.0f * fTemp343 - fRec247[1];
			float fTemp344 = fRec248[1] + fSlow1420 * fTemp343;
			fRec248[0] = 2.0f * fTemp344 - fRec248[1];
			float fTemp345 = fTemp341 - (fSlow1429 * fRec249[1] + fRec250[1]);
			fRec249[0] = fRec249[1] + fSlow1431 * fTemp345;
			float fTemp346 = fRec249[1] + fSlow1430 * fTemp345;
			fRec250[0] = fRec250[1] + fSlow1432 * fTemp346;
			float fTemp347 = fTemp341 - (fSlow1437 * fRec251[1] + fRec252[1]);
			fRec251[0] = fRec251[1] + fSlow1439 * fTemp347;
			float fTemp348 = fRec251[1] + fSlow1438 * fTemp347;
			fRec252[0] = fRec252[1] + fSlow1440 * fTemp348;
			float fTemp349 = fTemp341 - fSlow1450 * (fSlow1426 * fRec253[1] + fSlow1450 * (fSlow1446 * fRec253[1] + fRec254[1]));
			float fTemp350 = fRec253[1] + fSlow1449 * fTemp349;
			fRec253[0] = 2.0f * fTemp350 - fRec253[1];
			float fTemp351 = fRec254[1] + fSlow1446 * fTemp350;
			fRec254[0] = 2.0f * fTemp351 - fRec254[1];
			float fTemp352 = fTemp341 - (fSlow1447 * fRec255[1] + fRec256[1]);
			fRec255[0] = fRec255[1] + fSlow1452 * fTemp352;
			float fTemp353 = fRec255[1] + fSlow1451 * fTemp352;
			fRec256[0] = fRec256[1] + fSlow1453 * fTemp353;
			float fTemp354 = ((iSlow127) ? ((iSlow1442) ? fTemp341 - fSlow1426 * fTemp353 : ((iSlow1443) ? fSlow1448 * fTemp349 : fSlow1445 * fTemp351)) : ((iSlow128) ? fSlow1423 * (fSlow1423 * fTemp341 + fSlow1435 * fTemp348) + fSlow1441 * (fRec252[1] + fSlow1436 * fTemp348) : ((iSlow129) ? fTemp341 + fSlow1424 * fTemp346 + fSlow1434 * (fRec250[1] + fSlow1428 * fTemp346) : fSlow141 * fTemp342 + fSlow1419 * (fSlow1422 * fTemp343 + fSlow1419 * fTemp344))));
			float fTemp355 = ((iSlow125) ? fTemp354 : ((iSlow125) ? 0.0f : fTemp354));
			float fTemp356 = fTemp355 - fSlow1455 * (fSlow123 * fRec257[1] + fSlow1455 * (fSlow1456 * fRec257[1] + fRec258[1]));
			float fTemp357 = fRec257[1] + fSlow1457 * fTemp356;
			fRec257[0] = 2.0f * fTemp357 - fRec257[1];
			float fTemp358 = fRec258[1] + fSlow1456 * fTemp357;
			fRec258[0] = 2.0f * fTemp358 - fRec258[1];
			float fTemp359 = fTemp355 - (fSlow1465 * fRec259[1] + fRec260[1]);
			fRec259[0] = fRec259[1] + fSlow1467 * fTemp359;
			float fTemp360 = fRec259[1] + fSlow1466 * fTemp359;
			fRec260[0] = fRec260[1] + fSlow1468 * fTemp360;
			float fTemp361 = fTemp355 - (fSlow1473 * fRec261[1] + fRec262[1]);
			fRec261[0] = fRec261[1] + fSlow1475 * fTemp361;
			float fTemp362 = fRec261[1] + fSlow1474 * fTemp361;
			fRec262[0] = fRec262[1] + fSlow1476 * fTemp362;
			float fTemp363 = fTemp355 - fSlow1486 * (fSlow1462 * fRec263[1] + fSlow1486 * (fSlow1482 * fRec263[1] + fRec264[1]));
			float fTemp364 = fRec263[1] + fSlow1485 * fTemp363;
			fRec263[0] = 2.0f * fTemp364 - fRec263[1];
			float fTemp365 = fRec264[1] + fSlow1482 * fTemp364;
			fRec264[0] = 2.0f * fTemp365 - fRec264[1];
			float fTemp366 = fTemp355 - (fSlow1483 * fRec265[1] + fRec266[1]);
			fRec265[0] = fRec265[1] + fSlow1488 * fTemp366;
			float fTemp367 = fRec265[1] + fSlow1487 * fTemp366;
			fRec266[0] = fRec266[1] + fSlow1489 * fTemp367;
			float fTemp368 = ((iSlow110) ? ((iSlow1478) ? fTemp355 - fSlow1462 * fTemp367 : ((iSlow1479) ? fSlow1484 * fTemp363 : fSlow1481 * fTemp365)) : ((iSlow111) ? fSlow1459 * (fSlow1459 * fTemp355 + fSlow1471 * fTemp362) + fSlow1477 * (fRec262[1] + fSlow1472 * fTemp362) : ((iSlow112) ? fTemp355 + fSlow1460 * fTemp360 + fSlow1470 * (fRec260[1] + fSlow1464 * fTemp360) : fSlow124 * fTemp356 + fSlow1455 * (fSlow1458 * fTemp357 + fSlow1455 * fTemp358))));
			float fTemp369 = ((iSlow108) ? fTemp368 : ((iSlow108) ? 0.0f : fTemp368));
			float fTemp370 = fTemp369 - fSlow1491 * (fSlow106 * fRec267[1] + fSlow1491 * (fSlow1492 * fRec267[1] + fRec268[1]));
			float fTemp371 = fRec267[1] + fSlow1493 * fTemp370;
			fRec267[0] = 2.0f * fTemp371 - fRec267[1];
			float fTemp372 = fRec268[1] + fSlow1492 * fTemp371;
			fRec268[0] = 2.0f * fTemp372 - fRec268[1];
			float fTemp373 = fTemp369 - (fSlow1501 * fRec269[1] + fRec270[1]);
			fRec269[0] = fRec269[1] + fSlow1503 * fTemp373;
			float fTemp374 = fRec269[1] + fSlow1502 * fTemp373;
			fRec270[0] = fRec270[1] + fSlow1504 * fTemp374;
			float fTemp375 = fTemp369 - (fSlow1509 * fRec271[1] + fRec272[1]);
			fRec271[0] = fRec271[1] + fSlow1511 * fTemp375;
			float fTemp376 = fRec271[1] + fSlow1510 * fTemp375;
			fRec272[0] = fRec272[1] + fSlow1512 * fTemp376;
			float fTemp377 = fTemp369 - fSlow1522 * (fSlow1498 * fRec273[1] + fSlow1522 * (fSlow1518 * fRec273[1] + fRec274[1]));
			float fTemp378 = fRec273[1] + fSlow1521 * fTemp377;
			fRec273[0] = 2.0f * fTemp378 - fRec273[1];
			float fTemp379 = fRec274[1] + fSlow1518 * fTemp378;
			fRec274[0] = 2.0f * fTemp379 - fRec274[1];
			float fTemp380 = fTemp369 - (fSlow1519 * fRec275[1] + fRec276[1]);
			fRec275[0] = fRec275[1] + fSlow1524 * fTemp380;
			float fTemp381 = fRec275[1] + fSlow1523 * fTemp380;
			fRec276[0] = fRec276[1] + fSlow1525 * fTemp381;
			float fTemp382 = ((iSlow93) ? ((iSlow1514) ? fTemp369 - fSlow1498 * fTemp381 : ((iSlow1515) ? fSlow1520 * fTemp377 : fSlow1517 * fTemp379)) : ((iSlow94) ? fSlow1495 * (fSlow1495 * fTemp369 + fSlow1507 * fTemp376) + fSlow1513 * (fRec272[1] + fSlow1508 * fTemp376) : ((iSlow95) ? fTemp369 + fSlow1496 * fTemp374 + fSlow1506 * (fRec270[1] + fSlow1500 * fTemp374) : fSlow107 * fTemp370 + fSlow1491 * (fSlow1494 * fTemp371 + fSlow1491 * fTemp372))));
			float fTemp383 = ((iSlow91) ? fTemp382 : ((iSlow91) ? 0.0f : fTemp382));
			float fTemp384 = fTemp383 - fSlow1527 * (fSlow89 * fRec277[1] + fSlow1527 * (fSlow1528 * fRec277[1] + fRec278[1]));
			float fTemp385 = fRec277[1] + fSlow1529 * fTemp384;
			fRec277[0] = 2.0f * fTemp385 - fRec277[1];
			float fTemp386 = fRec278[1] + fSlow1528 * fTemp385;
			fRec278[0] = 2.0f * fTemp386 - fRec278[1];
			float fTemp387 = fTemp383 - (fSlow1537 * fRec279[1] + fRec280[1]);
			fRec279[0] = fRec279[1] + fSlow1539 * fTemp387;
			float fTemp388 = fRec279[1] + fSlow1538 * fTemp387;
			fRec280[0] = fRec280[1] + fSlow1540 * fTemp388;
			float fTemp389 = fTemp383 - (fSlow1545 * fRec281[1] + fRec282[1]);
			fRec281[0] = fRec281[1] + fSlow1547 * fTemp389;
			float fTemp390 = fRec281[1] + fSlow1546 * fTemp389;
			fRec282[0] = fRec282[1] + fSlow1548 * fTemp390;
			float fTemp391 = fTemp383 - fSlow1558 * (fSlow1534 * fRec283[1] + fSlow1558 * (fSlow1554 * fRec283[1] + fRec284[1]));
			float fTemp392 = fRec283[1] + fSlow1557 * fTemp391;
			fRec283[0] = 2.0f * fTemp392 - fRec283[1];
			float fTemp393 = fRec284[1] + fSlow1554 * fTemp392;
			fRec284[0] = 2.0f * fTemp393 - fRec284[1];
			float fTemp394 = fTemp383 - (fSlow1555 * fRec285[1] + fRec286[1]);
			fRec285[0] = fRec285[1] + fSlow1560 * fTemp394;
			float fTemp395 = fRec285[1] + fSlow1559 * fTemp394;
			fRec286[0] = fRec286[1] + fSlow1561 * fTemp395;
			float fTemp396 = ((iSlow76) ? ((iSlow1550) ? fTemp383 - fSlow1534 * fTemp395 : ((iSlow1551) ? fSlow1556 * fTemp391 : fSlow1553 * fTemp393)) : ((iSlow77) ? fSlow1531 * (fSlow1531 * fTemp383 + fSlow1543 * fTemp390) + fSlow1549 * (fRec282[1] + fSlow1544 * fTemp390) : ((iSlow78) ? fTemp383 + fSlow1532 * fTemp388 + fSlow1542 * (fRec280[1] + fSlow1536 * fTemp388) : fSlow90 * fTemp384 + fSlow1527 * (fSlow1530 * fTemp385 + fSlow1527 * fTemp386))));
			float fTemp397 = ((iSlow74) ? fTemp396 : ((iSlow74) ? 0.0f : fTemp396));
			float fTemp398 = fTemp397 - fSlow1563 * (fSlow72 * fRec287[1] + fSlow1563 * (fSlow1564 * fRec287[1] + fRec288[1]));
			float fTemp399 = fRec287[1] + fSlow1565 * fTemp398;
			fRec287[0] = 2.0f * fTemp399 - fRec287[1];
			float fTemp400 = fRec288[1] + fSlow1564 * fTemp399;
			fRec288[0] = 2.0f * fTemp400 - fRec288[1];
			float fTemp401 = fTemp397 - (fSlow1573 * fRec289[1] + fRec290[1]);
			fRec289[0] = fRec289[1] + fSlow1575 * fTemp401;
			float fTemp402 = fRec289[1] + fSlow1574 * fTemp401;
			fRec290[0] = fRec290[1] + fSlow1576 * fTemp402;
			float fTemp403 = fTemp397 - (fSlow1581 * fRec291[1] + fRec292[1]);
			fRec291[0] = fRec291[1] + fSlow1583 * fTemp403;
			float fTemp404 = fRec291[1] + fSlow1582 * fTemp403;
			fRec292[0] = fRec292[1] + fSlow1584 * fTemp404;
			float fTemp405 = fTemp397 - fSlow1594 * (fSlow1570 * fRec293[1] + fSlow1594 * (fSlow1590 * fRec293[1] + fRec294[1]));
			float fTemp406 = fRec293[1] + fSlow1593 * fTemp405;
			fRec293[0] = 2.0f * fTemp406 - fRec293[1];
			float fTemp407 = fRec294[1] + fSlow1590 * fTemp406;
			fRec294[0] = 2.0f * fTemp407 - fRec294[1];
			float fTemp408 = fTemp397 - (fSlow1591 * fRec295[1] + fRec296[1]);
			fRec295[0] = fRec295[1] + fSlow1596 * fTemp408;
			float fTemp409 = fRec295[1] + fSlow1595 * fTemp408;
			fRec296[0] = fRec296[1] + fSlow1597 * fTemp409;
			float fTemp410 = ((iSlow59) ? ((iSlow1586) ? fTemp397 - fSlow1570 * fTemp409 : ((iSlow1587) ? fSlow1592 * fTemp405 : fSlow1589 * fTemp407)) : ((iSlow60) ? fSlow1567 * (fSlow1567 * fTemp397 + fSlow1579 * fTemp404) + fSlow1585 * (fRec292[1] + fSlow1580 * fTemp404) : ((iSlow61) ? fTemp397 + fSlow1568 * fTemp402 + fSlow1578 * (fRec290[1] + fSlow1572 * fTemp402) : fSlow73 * fTemp398 + fSlow1563 * (fSlow1566 * fTemp399 + fSlow1563 * fTemp400))));
			float fTemp411 = ((iSlow57) ? fTemp410 : ((iSlow57) ? 0.0f : fTemp410));
			float fTemp412 = fTemp411 - fSlow1599 * (fSlow55 * fRec297[1] + fSlow1599 * (fSlow1600 * fRec297[1] + fRec298[1]));
			float fTemp413 = fRec297[1] + fSlow1601 * fTemp412;
			fRec297[0] = 2.0f * fTemp413 - fRec297[1];
			float fTemp414 = fRec298[1] + fSlow1600 * fTemp413;
			fRec298[0] = 2.0f * fTemp414 - fRec298[1];
			float fTemp415 = fTemp411 - (fSlow1609 * fRec299[1] + fRec300[1]);
			fRec299[0] = fRec299[1] + fSlow1611 * fTemp415;
			float fTemp416 = fRec299[1] + fSlow1610 * fTemp415;
			fRec300[0] = fRec300[1] + fSlow1612 * fTemp416;
			float fTemp417 = fTemp411 - (fSlow1617 * fRec301[1] + fRec302[1]);
			fRec301[0] = fRec301[1] + fSlow1619 * fTemp417;
			float fTemp418 = fRec301[1] + fSlow1618 * fTemp417;
			fRec302[0] = fRec302[1] + fSlow1620 * fTemp418;
			float fTemp419 = fTemp411 - fSlow1630 * (fSlow1606 * fRec303[1] + fSlow1630 * (fSlow1626 * fRec303[1] + fRec304[1]));
			float fTemp420 = fRec303[1] + fSlow1629 * fTemp419;
			fRec303[0] = 2.0f * fTemp420 - fRec303[1];
			float fTemp421 = fRec304[1] + fSlow1626 * fTemp420;
			fRec304[0] = 2.0f * fTemp421 - fRec304[1];
			float fTemp422 = fTemp411 - (fSlow1627 * fRec305[1] + fRec306[1]);
			fRec305[0] = fRec305[1] + fSlow1632 * fTemp422;
			float fTemp423 = fRec305[1] + fSlow1631 * fTemp422;
			fRec306[0] = fRec306[1] + fSlow1633 * fTemp423;
			float fTemp424 = ((iSlow42) ? ((iSlow1622) ? fTemp411 - fSlow1606 * fTemp423 : ((iSlow1623) ? fSlow1628 * fTemp419 : fSlow1625 * fTemp421)) : ((iSlow43) ? fSlow1603 * (fSlow1603 * fTemp411 + fSlow1615 * fTemp418) + fSlow1621 * (fRec302[1] + fSlow1616 * fTemp418) : ((iSlow44) ? fTemp411 + fSlow1604 * fTemp416 + fSlow1614 * (fRec300[1] + fSlow1608 * fTemp416) : fSlow56 * fTemp412 + fSlow1599 * (fSlow1602 * fTemp413 + fSlow1599 * fTemp414))));
			float fTemp425 = ((iSlow40) ? fTemp424 : ((iSlow40) ? 0.0f : fTemp424));
			float fTemp426 = fTemp425 - fSlow1635 * (fSlow38 * fRec307[1] + fSlow1635 * (fSlow1636 * fRec307[1] + fRec308[1]));
			float fTemp427 = fRec307[1] + fSlow1637 * fTemp426;
			fRec307[0] = 2.0f * fTemp427 - fRec307[1];
			float fTemp428 = fRec308[1] + fSlow1636 * fTemp427;
			fRec308[0] = 2.0f * fTemp428 - fRec308[1];
			float fTemp429 = fTemp425 - (fSlow1645 * fRec309[1] + fRec310[1]);
			fRec309[0] = fRec309[1] + fSlow1647 * fTemp429;
			float fTemp430 = fRec309[1] + fSlow1646 * fTemp429;
			fRec310[0] = fRec310[1] + fSlow1648 * fTemp430;
			float fTemp431 = fTemp425 - (fSlow1653 * fRec311[1] + fRec312[1]);
			fRec311[0] = fRec311[1] + fSlow1655 * fTemp431;
			float fTemp432 = fRec311[1] + fSlow1654 * fTemp431;
			fRec312[0] = fRec312[1] + fSlow1656 * fTemp432;
			float fTemp433 = fTemp425 - fSlow1666 * (fSlow1642 * fRec313[1] + fSlow1666 * (fSlow1662 * fRec313[1] + fRec314[1]));
			float fTemp434 = fRec313[1] + fSlow1665 * fTemp433;
			fRec313[0] = 2.0f * fTemp434 - fRec313[1];
			float fTemp435 = fRec314[1] + fSlow1662 * fTemp434;
			fRec314[0] = 2.0f * fTemp435 - fRec314[1];
			float fTemp436 = fTemp425 - (fSlow1663 * fRec315[1] + fRec316[1]);
			fRec315[0] = fRec315[1] + fSlow1668 * fTemp436;
			float fTemp437 = fRec315[1] + fSlow1667 * fTemp436;
			fRec316[0] = fRec316[1] + fSlow1669 * fTemp437;
			float fTemp438 = ((iSlow25) ? ((iSlow1658) ? fTemp425 - fSlow1642 * fTemp437 : ((iSlow1659) ? fSlow1664 * fTemp433 : fSlow1661 * fTemp435)) : ((iSlow26) ? fSlow1639 * (fSlow1639 * fTemp425 + fSlow1651 * fTemp432) + fSlow1657 * (fRec312[1] + fSlow1652 * fTemp432) : ((iSlow27) ? fTemp425 + fSlow1640 * fTemp430 + fSlow1650 * (fRec310[1] + fSlow1644 * fTemp430) : fSlow39 * fTemp426 + fSlow1635 * (fSlow1638 * fTemp427 + fSlow1635 * fTemp428))));
			float fTemp439 = ((iSlow23) ? fTemp438 : ((iSlow23) ? 0.0f : fTemp438));
			float fTemp440 = fTemp439 - fSlow1671 * (fSlow21 * fRec317[1] + fSlow1671 * (fSlow1672 * fRec317[1] + fRec318[1]));
			float fTemp441 = fRec317[1] + fSlow1673 * fTemp440;
			fRec317[0] = 2.0f * fTemp441 - fRec317[1];
			float fTemp442 = fRec318[1] + fSlow1672 * fTemp441;
			fRec318[0] = 2.0f * fTemp442 - fRec318[1];
			float fTemp443 = fTemp439 - (fSlow1681 * fRec319[1] + fRec320[1]);
			fRec319[0] = fRec319[1] + fSlow1683 * fTemp443;
			float fTemp444 = fRec319[1] + fSlow1682 * fTemp443;
			fRec320[0] = fRec320[1] + fSlow1684 * fTemp444;
			float fTemp445 = fTemp439 - (fSlow1689 * fRec321[1] + fRec322[1]);
			fRec321[0] = fRec321[1] + fSlow1691 * fTemp445;
			float fTemp446 = fRec321[1] + fSlow1690 * fTemp445;
			fRec322[0] = fRec322[1] + fSlow1692 * fTemp446;
			float fTemp447 = fTemp439 - fSlow1702 * (fSlow1678 * fRec323[1] + fSlow1702 * (fSlow1698 * fRec323[1] + fRec324[1]));
			float fTemp448 = fRec323[1] + fSlow1701 * fTemp447;
			fRec323[0] = 2.0f * fTemp448 - fRec323[1];
			float fTemp449 = fRec324[1] + fSlow1698 * fTemp448;
			fRec324[0] = 2.0f * fTemp449 - fRec324[1];
			float fTemp450 = fTemp439 - (fSlow1699 * fRec325[1] + fRec326[1]);
			fRec325[0] = fRec325[1] + fSlow1704 * fTemp450;
			float fTemp451 = fRec325[1] + fSlow1703 * fTemp450;
			fRec326[0] = fRec326[1] + fSlow1705 * fTemp451;
			float fTemp452 = ((iSlow8) ? ((iSlow1694) ? fTemp439 - fSlow1678 * fTemp451 : ((iSlow1695) ? fSlow1700 * fTemp447 : fSlow1697 * fTemp449)) : ((iSlow9) ? fSlow1675 * (fSlow1675 * fTemp439 + fSlow1687 * fTemp446) + fSlow1693 * (fRec322[1] + fSlow1688 * fTemp446) : ((iSlow10) ? fTemp439 + fSlow1676 * fTemp444 + fSlow1686 * (fRec320[1] + fSlow1680 * fTemp444) : fSlow22 * fTemp440 + fSlow1671 * (fSlow1674 * fTemp441 + fSlow1671 * fTemp442))));
			float fTemp453 = ((iSlow6) ? fTemp452 : ((iSlow6) ? 0.0f : fTemp452));
			float fTemp454 = ((iSlow5) ? 0.0f : fTemp453) - fRec327[1];
			fRec327[0] = fRec327[1] + fConst30 * fTemp454;
			float fTemp455 = fConst25 * fTemp454;
			float fTemp456 = fTemp455 - (fConst22 * fRec5[1] + fRec6[1]);
			fRec5[0] = fRec5[1] + fConst24 * fTemp456;
			float fTemp457 = fRec5[1] + fConst23 * fTemp456;
			fRec6[0] = fRec6[1] + fConst31 * fTemp457;
			float fTemp458 = fRec327[1] + fConst29 * fTemp454 - (fConst22 * fRec328[1] + fRec329[1]);
			fRec328[0] = fRec328[1] + fConst24 * fTemp458;
			float fTemp459 = fRec328[1] + fConst23 * fTemp458;
			fRec329[0] = fRec329[1] + fConst31 * fTemp459;
			float fTemp460 = ((iSlow5) ? fTemp453 : fConst21 * fTemp457 + fTemp455 + fSlow1706 * (fRec329[1] + fConst20 * fTemp459) - fRec6[1]);
			float fTemp461 = ((iSlow3) ? 0.0f : fTemp460) - fRec330[1];
			fRec330[0] = fRec330[1] + fConst33 * fTemp461;
			float fTemp462 = fConst19 * fTemp461;
			float fTemp463 = fTemp462 - (fConst16 * fRec3[1] + fRec4[1]);
			fRec3[0] = fRec3[1] + fConst18 * fTemp463;
			float fTemp464 = fRec3[1] + fConst17 * fTemp463;
			fRec4[0] = fRec4[1] + fConst34 * fTemp464;
			float fTemp465 = fRec330[1] + fConst32 * fTemp461 - (fConst16 * fRec331[1] + fRec332[1]);
			fRec331[0] = fRec331[1] + fConst18 * fTemp465;
			float fTemp466 = fRec331[1] + fConst17 * fTemp465;
			fRec332[0] = fRec332[1] + fConst34 * fTemp466;
			float fTemp467 = fConst15 * fTemp464 + fTemp462 + 1.3335215f * (fRec332[1] + fConst14 * fTemp466) - (fRec4[1] + fRec2[1]);
			fRec2[0] = fRec2[1] + fConst13 * fTemp467;
			float fTemp468 = fRec2[1] + fConst12 * fTemp467 - (fConst8 * fRec0[1] + fRec1[1]);
			fRec0[0] = fRec0[1] + fConst10 * fTemp468;
			float fTemp469 = fRec0[1] + fConst9 * fTemp468;
			fRec1[0] = fRec1[1] + fConst35 * fTemp469;
			float fTemp470 = fConst11 * fTemp467;
			float fTemp471 = fTemp470 - (fConst8 * fRec333[1] + fRec334[1]);
			fRec333[0] = fRec333[1] + fConst10 * fTemp471;
			float fTemp472 = fRec333[1] + fConst9 * fTemp471;
			fRec334[0] = fRec334[1] + fConst35 * fTemp472;
			float fTemp473 = ((iSlow3) ? fTemp460 : fConst7 * fTemp469 + 1.2589254f * (fTemp470 - (fRec334[1] + fConst7 * fTemp472 + fTemp472)) + fRec1[1]);
			float fTemp474 = ((iSlow2) ? 0.0f : fTemp473) - fConst37 * (fConst37 * (fConst38 * fRec335[1] + fRec336[1]) + fConst5 * fRec335[1]);
			float fTemp475 = fRec335[1] + fConst39 * fTemp474;
			fRec335[0] = 2.0f * fTemp475 - fRec335[1];
			float fTemp476 = fRec336[1] + fConst38 * fTemp475;
			fRec336[0] = 2.0f * fTemp476 - fRec336[1];
			float fTemp477 = ((iSlow2) ? fTemp473 : fConst6 * fTemp474 + fConst37 * (fConst37 * fTemp476 + fConst40 * fTemp475));
			float fTemp478 = fTemp477 - fRec337[1];
			fRec337[0] = fRec337[1] + fConst43 * fTemp478;
			float fTemp479 = fRec337[1] + fConst42 * fTemp478;
			float fTemp480 = std::fabs(fTemp479);
			fVec0[0] = fTemp480;
			fRec338[0] = fConst44 * (fRec338[1] + std::min<float>(3.4028235e+38f, fVec0[1] - fTemp480));
			float fTemp481 = fTemp477 + fSlow1707 * fTemp479 * std::max<float>(0.0f, 0.18f - (fTemp480 + fRec338[0]));
			float fTemp482 = ((iSlow1) ? 0.0f : fTemp481);
			float fTemp483 = fTemp2 - fTemp3;
			float fTemp484 = fSlow551 * fTemp483;
			float fTemp485 = fTemp484 - fSlow554 * (fSlow548 * fRec347[1] + fSlow554 * (fSlow555 * fRec347[1] + fRec348[1]));
			float fTemp486 = fRec347[1] + fSlow556 * fTemp485;
			fRec347[0] = 2.0f * fTemp486 - fRec347[1];
			float fTemp487 = fRec348[1] + fSlow555 * fTemp486;
			fRec348[0] = 2.0f * fTemp487 - fRec348[1];
			float fTemp488 = fTemp484 - (fSlow564 * fRec349[1] + fRec350[1]);
			fRec349[0] = fRec349[1] + fSlow566 * fTemp488;
			float fTemp489 = fRec349[1] + fSlow565 * fTemp488;
			fRec350[0] = fRec350[1] + fSlow567 * fTemp489;
			float fTemp490 = fTemp484 - (fSlow573 * fRec351[1] + fRec352[1]);
			fRec351[0] = fRec351[1] + fSlow575 * fTemp490;
			float fTemp491 = fRec351[1] + fSlow574 * fTemp490;
			fRec352[0] = fRec352[1] + fSlow576 * fTemp491;
			float fTemp492 = fTemp484 - fSlow586 * (fSlow561 * fRec353[1] + fSlow586 * (fSlow582 * fRec353[1] + fRec354[1]));
			float fTemp493 = fRec353[1] + fSlow585 * fTemp492;
			fRec353[0] = 2.0f * fTemp493 - fRec353[1];
			float fTemp494 = fRec354[1] + fSlow582 * fTemp493;
			fRec354[0] = 2.0f * fTemp494 - fRec354[1];
			float fTemp495 = fTemp484 - (fSlow583 * fRec355[1] + fRec356[1]);
			fRec355[0] = fRec355[1] + fSlow588 * fTemp495;
			float fTemp496 = fRec355[1] + fSlow587 * fTemp495;
			fRec356[0] = fRec356[1] + fSlow589 * fTemp496;
			float fTemp497 = ((iSlow535) ? ((iSlow578) ? fTemp484 - fSlow561 * fTemp496 : ((iSlow579) ? fSlow584 * fTemp492 : fSlow581 * fTemp494)) : ((iSlow536) ? fSlow558 * (fSlow570 * fTemp483 + fSlow571 * fTemp491) + fSlow577 * (fRec352[1] + fSlow572 * fTemp491) : ((iSlow537) ? fTemp484 + fSlow559 * fTemp489 + fSlow569 * (fRec350[1] + fSlow563 * fTemp489) : fSlow549 * fTemp485 + fSlow554 * (fSlow557 * fTemp486 + fSlow554 * fTemp487))));
			float fTemp498 = ((iSlow533) ? fTemp497 : ((iSlow533) ? 0.0f : fTemp497));
			float fTemp499 = fTemp498 - fSlow591 * (fSlow531 * fRec357[1] + fSlow591 * (fSlow592 * fRec357[1] + fRec358[1]));
			float fTemp500 = fRec357[1] + fSlow593 * fTemp499;
			fRec357[0] = 2.0f * fTemp500 - fRec357[1];
			float fTemp501 = fRec358[1] + fSlow592 * fTemp500;
			fRec358[0] = 2.0f * fTemp501 - fRec358[1];
			float fTemp502 = fTemp498 - (fSlow601 * fRec359[1] + fRec360[1]);
			fRec359[0] = fRec359[1] + fSlow603 * fTemp502;
			float fTemp503 = fRec359[1] + fSlow602 * fTemp502;
			fRec360[0] = fRec360[1] + fSlow604 * fTemp503;
			float fTemp504 = fTemp498 - (fSlow609 * fRec361[1] + fRec362[1]);
			fRec361[0] = fRec361[1] + fSlow611 * fTemp504;
			float fTemp505 = fRec361[1] + fSlow610 * fTemp504;
			fRec362[0] = fRec362[1] + fSlow612 * fTemp505;
			float fTemp506 = fTemp498 - fSlow622 * (fSlow598 * fRec363[1] + fSlow622 * (fSlow618 * fRec363[1] + fRec364[1]));
			float fTemp507 = fRec363[1] + fSlow621 * fTemp506;
			fRec363[0] = 2.0f * fTemp507 - fRec363[1];
			float fTemp508 = fRec364[1] + fSlow618 * fTemp507;
			fRec364[0] = 2.0f * fTemp508 - fRec364[1];
			float fTemp509 = fTemp498 - (fSlow619 * fRec365[1] + fRec366[1]);
			fRec365[0] = fRec365[1] + fSlow624 * fTemp509;
			float fTemp510 = fRec365[1] + fSlow623 * fTemp509;
			fRec366[0] = fRec366[1] + fSlow625 * fTemp510;
			float fTemp511 = ((iSlow518) ? ((iSlow614) ? fTemp498 - fSlow598 * fTemp510 : ((iSlow615) ? fSlow620 * fTemp506 : fSlow617 * fTemp508)) : ((iSlow519) ? fSlow595 * (fSlow595 * fTemp498 + fSlow607 * fTemp505) + fSlow613 * (fRec362[1] + fSlow608 * fTemp505) : ((iSlow520) ? fTemp498 + fSlow596 * fTemp503 + fSlow606 * (fRec360[1] + fSlow600 * fTemp503) : fSlow532 * fTemp499 + fSlow591 * (fSlow594 * fTemp500 + fSlow591 * fTemp501))));
			float fTemp512 = ((iSlow516) ? fTemp511 : ((iSlow516) ? 0.0f : fTemp511));
			float fTemp513 = fTemp512 - fSlow627 * (fSlow514 * fRec367[1] + fSlow627 * (fSlow628 * fRec367[1] + fRec368[1]));
			float fTemp514 = fRec367[1] + fSlow629 * fTemp513;
			fRec367[0] = 2.0f * fTemp514 - fRec367[1];
			float fTemp515 = fRec368[1] + fSlow628 * fTemp514;
			fRec368[0] = 2.0f * fTemp515 - fRec368[1];
			float fTemp516 = fTemp512 - (fSlow637 * fRec369[1] + fRec370[1]);
			fRec369[0] = fRec369[1] + fSlow639 * fTemp516;
			float fTemp517 = fRec369[1] + fSlow638 * fTemp516;
			fRec370[0] = fRec370[1] + fSlow640 * fTemp517;
			float fTemp518 = fTemp512 - (fSlow645 * fRec371[1] + fRec372[1]);
			fRec371[0] = fRec371[1] + fSlow647 * fTemp518;
			float fTemp519 = fRec371[1] + fSlow646 * fTemp518;
			fRec372[0] = fRec372[1] + fSlow648 * fTemp519;
			float fTemp520 = fTemp512 - fSlow658 * (fSlow634 * fRec373[1] + fSlow658 * (fSlow654 * fRec373[1] + fRec374[1]));
			float fTemp521 = fRec373[1] + fSlow657 * fTemp520;
			fRec373[0] = 2.0f * fTemp521 - fRec373[1];
			float fTemp522 = fRec374[1] + fSlow654 * fTemp521;
			fRec374[0] = 2.0f * fTemp522 - fRec374[1];
			float fTemp523 = fTemp512 - (fSlow655 * fRec375[1] + fRec376[1]);
			fRec375[0] = fRec375[1] + fSlow660 * fTemp523;
			float fTemp524 = fRec375[1] + fSlow659 * fTemp523;
			fRec376[0] = fRec376[1] + fSlow661 * fTemp524;
			float fTemp525 = ((iSlow501) ? ((iSlow650) ? fTemp512 - fSlow634 * fTemp524 : ((iSlow651) ? fSlow656 * fTemp520 : fSlow653 * fTemp522)) : ((iSlow502) ? fSlow631 * (fSlow631 * fTemp512 + fSlow643 * fTemp519) + fSlow649 * (fRec372[1] + fSlow644 * fTemp519) : ((iSlow503) ? fTemp512 + fSlow632 * fTemp517 + fSlow642 * (fRec370[1] + fSlow636 * fTemp517) : fSlow515 * fTemp513 + fSlow627 * (fSlow630 * fTemp514 + fSlow627 * fTemp515))));
			float fTemp526 = ((iSlow499) ? fTemp525 : ((iSlow499) ? 0.0f : fTemp525));
			float fTemp527 = fTemp526 - fSlow663 * (fSlow497 * fRec377[1] + fSlow663 * (fSlow664 * fRec377[1] + fRec378[1]));
			float fTemp528 = fRec377[1] + fSlow665 * fTemp527;
			fRec377[0] = 2.0f * fTemp528 - fRec377[1];
			float fTemp529 = fRec378[1] + fSlow664 * fTemp528;
			fRec378[0] = 2.0f * fTemp529 - fRec378[1];
			float fTemp530 = fTemp526 - (fSlow673 * fRec379[1] + fRec380[1]);
			fRec379[0] = fRec379[1] + fSlow675 * fTemp530;
			float fTemp531 = fRec379[1] + fSlow674 * fTemp530;
			fRec380[0] = fRec380[1] + fSlow676 * fTemp531;
			float fTemp532 = fTemp526 - (fSlow681 * fRec381[1] + fRec382[1]);
			fRec381[0] = fRec381[1] + fSlow683 * fTemp532;
			float fTemp533 = fRec381[1] + fSlow682 * fTemp532;
			fRec382[0] = fRec382[1] + fSlow684 * fTemp533;
			float fTemp534 = fTemp526 - fSlow694 * (fSlow670 * fRec383[1] + fSlow694 * (fSlow690 * fRec383[1] + fRec384[1]));
			float fTemp535 = fRec383[1] + fSlow693 * fTemp534;
			fRec383[0] = 2.0f * fTemp535 - fRec383[1];
			float fTemp536 = fRec384[1] + fSlow690 * fTemp535;
			fRec384[0] = 2.0f * fTemp536 - fRec384[1];
			float fTemp537 = fTemp526 - (fSlow691 * fRec385[1] + fRec386[1]);
			fRec385[0] = fRec385[1] + fSlow696 * fTemp537;
			float fTemp538 = fRec385[1] + fSlow695 * fTemp537;
			fRec386[0] = fRec386[1] + fSlow697 * fTemp538;
			float fTemp539 = ((iSlow484) ? ((iSlow686) ? fTemp526 - fSlow670 * fTemp538 : ((iSlow687) ? fSlow692 * fTemp534 : fSlow689 * fTemp536)) : ((iSlow485) ? fSlow667 * (fSlow667 * fTemp526 + fSlow679 * fTemp533) + fSlow685 * (fRec382[1] + fSlow680 * fTemp533) : ((iSlow486) ? fTemp526 + fSlow668 * fTemp531 + fSlow678 * (fRec380[1] + fSlow672 * fTemp531) : fSlow498 * fTemp527 + fSlow663 * (fSlow666 * fTemp528 + fSlow663 * fTemp529))));
			float fTemp540 = ((iSlow482) ? fTemp539 : ((iSlow482) ? 0.0f : fTemp539));
			float fTemp541 = fTemp540 - fSlow699 * (fSlow480 * fRec387[1] + fSlow699 * (fSlow700 * fRec387[1] + fRec388[1]));
			float fTemp542 = fRec387[1] + fSlow701 * fTemp541;
			fRec387[0] = 2.0f * fTemp542 - fRec387[1];
			float fTemp543 = fRec388[1] + fSlow700 * fTemp542;
			fRec388[0] = 2.0f * fTemp543 - fRec388[1];
			float fTemp544 = fTemp540 - (fSlow709 * fRec389[1] + fRec390[1]);
			fRec389[0] = fRec389[1] + fSlow711 * fTemp544;
			float fTemp545 = fRec389[1] + fSlow710 * fTemp544;
			fRec390[0] = fRec390[1] + fSlow712 * fTemp545;
			float fTemp546 = fTemp540 - (fSlow717 * fRec391[1] + fRec392[1]);
			fRec391[0] = fRec391[1] + fSlow719 * fTemp546;
			float fTemp547 = fRec391[1] + fSlow718 * fTemp546;
			fRec392[0] = fRec392[1] + fSlow720 * fTemp547;
			float fTemp548 = fTemp540 - fSlow730 * (fSlow706 * fRec393[1] + fSlow730 * (fSlow726 * fRec393[1] + fRec394[1]));
			float fTemp549 = fRec393[1] + fSlow729 * fTemp548;
			fRec393[0] = 2.0f * fTemp549 - fRec393[1];
			float fTemp550 = fRec394[1] + fSlow726 * fTemp549;
			fRec394[0] = 2.0f * fTemp550 - fRec394[1];
			float fTemp551 = fTemp540 - (fSlow727 * fRec395[1] + fRec396[1]);
			fRec395[0] = fRec395[1] + fSlow732 * fTemp551;
			float fTemp552 = fRec395[1] + fSlow731 * fTemp551;
			fRec396[0] = fRec396[1] + fSlow733 * fTemp552;
			float fTemp553 = ((iSlow467) ? ((iSlow722) ? fTemp540 - fSlow706 * fTemp552 : ((iSlow723) ? fSlow728 * fTemp548 : fSlow725 * fTemp550)) : ((iSlow468) ? fSlow703 * (fSlow703 * fTemp540 + fSlow715 * fTemp547) + fSlow721 * (fRec392[1] + fSlow716 * fTemp547) : ((iSlow469) ? fTemp540 + fSlow704 * fTemp545 + fSlow714 * (fRec390[1] + fSlow708 * fTemp545) : fSlow481 * fTemp541 + fSlow699 * (fSlow702 * fTemp542 + fSlow699 * fTemp543))));
			float fTemp554 = ((iSlow465) ? fTemp553 : ((iSlow465) ? 0.0f : fTemp553));
			float fTemp555 = fTemp554 - fSlow735 * (fSlow463 * fRec397[1] + fSlow735 * (fSlow736 * fRec397[1] + fRec398[1]));
			float fTemp556 = fRec397[1] + fSlow737 * fTemp555;
			fRec397[0] = 2.0f * fTemp556 - fRec397[1];
			float fTemp557 = fRec398[1] + fSlow736 * fTemp556;
			fRec398[0] = 2.0f * fTemp557 - fRec398[1];
			float fTemp558 = fTemp554 - (fSlow745 * fRec399[1] + fRec400[1]);
			fRec399[0] = fRec399[1] + fSlow747 * fTemp558;
			float fTemp559 = fRec399[1] + fSlow746 * fTemp558;
			fRec400[0] = fRec400[1] + fSlow748 * fTemp559;
			float fTemp560 = fTemp554 - (fSlow753 * fRec401[1] + fRec402[1]);
			fRec401[0] = fRec401[1] + fSlow755 * fTemp560;
			float fTemp561 = fRec401[1] + fSlow754 * fTemp560;
			fRec402[0] = fRec402[1] + fSlow756 * fTemp561;
			float fTemp562 = fTemp554 - fSlow766 * (fSlow742 * fRec403[1] + fSlow766 * (fSlow762 * fRec403[1] + fRec404[1]));
			float fTemp563 = fRec403[1] + fSlow765 * fTemp562;
			fRec403[0] = 2.0f * fTemp563 - fRec403[1];
			float fTemp564 = fRec404[1] + fSlow762 * fTemp563;
			fRec404[0] = 2.0f * fTemp564 - fRec404[1];
			float fTemp565 = fTemp554 - (fSlow763 * fRec405[1] + fRec406[1]);
			fRec405[0] = fRec405[1] + fSlow768 * fTemp565;
			float fTemp566 = fRec405[1] + fSlow767 * fTemp565;
			fRec406[0] = fRec406[1] + fSlow769 * fTemp566;
			float fTemp567 = ((iSlow450) ? ((iSlow758) ? fTemp554 - fSlow742 * fTemp566 : ((iSlow759) ? fSlow764 * fTemp562 : fSlow761 * fTemp564)) : ((iSlow451) ? fSlow739 * (fSlow739 * fTemp554 + fSlow751 * fTemp561) + fSlow757 * (fRec402[1] + fSlow752 * fTemp561) : ((iSlow452) ? fTemp554 + fSlow740 * fTemp559 + fSlow750 * (fRec400[1] + fSlow744 * fTemp559) : fSlow464 * fTemp555 + fSlow735 * (fSlow738 * fTemp556 + fSlow735 * fTemp557))));
			float fTemp568 = ((iSlow448) ? fTemp567 : ((iSlow448) ? 0.0f : fTemp567));
			float fTemp569 = fTemp568 - fSlow771 * (fSlow446 * fRec407[1] + fSlow771 * (fSlow772 * fRec407[1] + fRec408[1]));
			float fTemp570 = fRec407[1] + fSlow773 * fTemp569;
			fRec407[0] = 2.0f * fTemp570 - fRec407[1];
			float fTemp571 = fRec408[1] + fSlow772 * fTemp570;
			fRec408[0] = 2.0f * fTemp571 - fRec408[1];
			float fTemp572 = fTemp568 - (fSlow781 * fRec409[1] + fRec410[1]);
			fRec409[0] = fRec409[1] + fSlow783 * fTemp572;
			float fTemp573 = fRec409[1] + fSlow782 * fTemp572;
			fRec410[0] = fRec410[1] + fSlow784 * fTemp573;
			float fTemp574 = fTemp568 - (fSlow789 * fRec411[1] + fRec412[1]);
			fRec411[0] = fRec411[1] + fSlow791 * fTemp574;
			float fTemp575 = fRec411[1] + fSlow790 * fTemp574;
			fRec412[0] = fRec412[1] + fSlow792 * fTemp575;
			float fTemp576 = fTemp568 - fSlow802 * (fSlow778 * fRec413[1] + fSlow802 * (fSlow798 * fRec413[1] + fRec414[1]));
			float fTemp577 = fRec413[1] + fSlow801 * fTemp576;
			fRec413[0] = 2.0f * fTemp577 - fRec413[1];
			float fTemp578 = fRec414[1] + fSlow798 * fTemp577;
			fRec414[0] = 2.0f * fTemp578 - fRec414[1];
			float fTemp579 = fTemp568 - (fSlow799 * fRec415[1] + fRec416[1]);
			fRec415[0] = fRec415[1] + fSlow804 * fTemp579;
			float fTemp580 = fRec415[1] + fSlow803 * fTemp579;
			fRec416[0] = fRec416[1] + fSlow805 * fTemp580;
			float fTemp581 = ((iSlow433) ? ((iSlow794) ? fTemp568 - fSlow778 * fTemp580 : ((iSlow795) ? fSlow800 * fTemp576 : fSlow797 * fTemp578)) : ((iSlow434) ? fSlow775 * (fSlow775 * fTemp568 + fSlow787 * fTemp575) + fSlow793 * (fRec412[1] + fSlow788 * fTemp575) : ((iSlow435) ? fTemp568 + fSlow776 * fTemp573 + fSlow786 * (fRec410[1] + fSlow780 * fTemp573) : fSlow447 * fTemp569 + fSlow771 * (fSlow774 * fTemp570 + fSlow771 * fTemp571))));
			float fTemp582 = ((iSlow431) ? fTemp581 : ((iSlow431) ? 0.0f : fTemp581));
			float fTemp583 = fTemp582 - fSlow807 * (fSlow429 * fRec417[1] + fSlow807 * (fSlow808 * fRec417[1] + fRec418[1]));
			float fTemp584 = fRec417[1] + fSlow809 * fTemp583;
			fRec417[0] = 2.0f * fTemp584 - fRec417[1];
			float fTemp585 = fRec418[1] + fSlow808 * fTemp584;
			fRec418[0] = 2.0f * fTemp585 - fRec418[1];
			float fTemp586 = fTemp582 - (fSlow817 * fRec419[1] + fRec420[1]);
			fRec419[0] = fRec419[1] + fSlow819 * fTemp586;
			float fTemp587 = fRec419[1] + fSlow818 * fTemp586;
			fRec420[0] = fRec420[1] + fSlow820 * fTemp587;
			float fTemp588 = fTemp582 - (fSlow825 * fRec421[1] + fRec422[1]);
			fRec421[0] = fRec421[1] + fSlow827 * fTemp588;
			float fTemp589 = fRec421[1] + fSlow826 * fTemp588;
			fRec422[0] = fRec422[1] + fSlow828 * fTemp589;
			float fTemp590 = fTemp582 - fSlow838 * (fSlow814 * fRec423[1] + fSlow838 * (fSlow834 * fRec423[1] + fRec424[1]));
			float fTemp591 = fRec423[1] + fSlow837 * fTemp590;
			fRec423[0] = 2.0f * fTemp591 - fRec423[1];
			float fTemp592 = fRec424[1] + fSlow834 * fTemp591;
			fRec424[0] = 2.0f * fTemp592 - fRec424[1];
			float fTemp593 = fTemp582 - (fSlow835 * fRec425[1] + fRec426[1]);
			fRec425[0] = fRec425[1] + fSlow840 * fTemp593;
			float fTemp594 = fRec425[1] + fSlow839 * fTemp593;
			fRec426[0] = fRec426[1] + fSlow841 * fTemp594;
			float fTemp595 = ((iSlow416) ? ((iSlow830) ? fTemp582 - fSlow814 * fTemp594 : ((iSlow831) ? fSlow836 * fTemp590 : fSlow833 * fTemp592)) : ((iSlow417) ? fSlow811 * (fSlow811 * fTemp582 + fSlow823 * fTemp589) + fSlow829 * (fRec422[1] + fSlow824 * fTemp589) : ((iSlow418) ? fTemp582 + fSlow812 * fTemp587 + fSlow822 * (fRec420[1] + fSlow816 * fTemp587) : fSlow430 * fTemp583 + fSlow807 * (fSlow810 * fTemp584 + fSlow807 * fTemp585))));
			float fTemp596 = ((iSlow414) ? fTemp595 : ((iSlow414) ? 0.0f : fTemp595));
			float fTemp597 = fTemp596 - fSlow843 * (fSlow412 * fRec427[1] + fSlow843 * (fSlow844 * fRec427[1] + fRec428[1]));
			float fTemp598 = fRec427[1] + fSlow845 * fTemp597;
			fRec427[0] = 2.0f * fTemp598 - fRec427[1];
			float fTemp599 = fRec428[1] + fSlow844 * fTemp598;
			fRec428[0] = 2.0f * fTemp599 - fRec428[1];
			float fTemp600 = fTemp596 - (fSlow853 * fRec429[1] + fRec430[1]);
			fRec429[0] = fRec429[1] + fSlow855 * fTemp600;
			float fTemp601 = fRec429[1] + fSlow854 * fTemp600;
			fRec430[0] = fRec430[1] + fSlow856 * fTemp601;
			float fTemp602 = fTemp596 - (fSlow861 * fRec431[1] + fRec432[1]);
			fRec431[0] = fRec431[1] + fSlow863 * fTemp602;
			float fTemp603 = fRec431[1] + fSlow862 * fTemp602;
			fRec432[0] = fRec432[1] + fSlow864 * fTemp603;
			float fTemp604 = fTemp596 - fSlow874 * (fSlow850 * fRec433[1] + fSlow874 * (fSlow870 * fRec433[1] + fRec434[1]));
			float fTemp605 = fRec433[1] + fSlow873 * fTemp604;
			fRec433[0] = 2.0f * fTemp605 - fRec433[1];
			float fTemp606 = fRec434[1] + fSlow870 * fTemp605;
			fRec434[0] = 2.0f * fTemp606 - fRec434[1];
			float fTemp607 = fTemp596 - (fSlow871 * fRec435[1] + fRec436[1]);
			fRec435[0] = fRec435[1] + fSlow876 * fTemp607;
			float fTemp608 = fRec435[1] + fSlow875 * fTemp607;
			fRec436[0] = fRec436[1] + fSlow877 * fTemp608;
			float fTemp609 = ((iSlow399) ? ((iSlow866) ? fTemp596 - fSlow850 * fTemp608 : ((iSlow867) ? fSlow872 * fTemp604 : fSlow869 * fTemp606)) : ((iSlow400) ? fSlow847 * (fSlow847 * fTemp596 + fSlow859 * fTemp603) + fSlow865 * (fRec432[1] + fSlow860 * fTemp603) : ((iSlow401) ? fTemp596 + fSlow848 * fTemp601 + fSlow858 * (fRec430[1] + fSlow852 * fTemp601) : fSlow413 * fTemp597 + fSlow843 * (fSlow846 * fTemp598 + fSlow843 * fTemp599))));
			float fTemp610 = ((iSlow397) ? fTemp609 : ((iSlow397) ? 0.0f : fTemp609));
			float fTemp611 = fTemp610 - fSlow879 * (fSlow395 * fRec437[1] + fSlow879 * (fSlow880 * fRec437[1] + fRec438[1]));
			float fTemp612 = fRec437[1] + fSlow881 * fTemp611;
			fRec437[0] = 2.0f * fTemp612 - fRec437[1];
			float fTemp613 = fRec438[1] + fSlow880 * fTemp612;
			fRec438[0] = 2.0f * fTemp613 - fRec438[1];
			float fTemp614 = fTemp610 - (fSlow889 * fRec439[1] + fRec440[1]);
			fRec439[0] = fRec439[1] + fSlow891 * fTemp614;
			float fTemp615 = fRec439[1] + fSlow890 * fTemp614;
			fRec440[0] = fRec440[1] + fSlow892 * fTemp615;
			float fTemp616 = fTemp610 - (fSlow897 * fRec441[1] + fRec442[1]);
			fRec441[0] = fRec441[1] + fSlow899 * fTemp616;
			float fTemp617 = fRec441[1] + fSlow898 * fTemp616;
			fRec442[0] = fRec442[1] + fSlow900 * fTemp617;
			float fTemp618 = fTemp610 - fSlow910 * (fSlow886 * fRec443[1] + fSlow910 * (fSlow906 * fRec443[1] + fRec444[1]));
			float fTemp619 = fRec443[1] + fSlow909 * fTemp618;
			fRec443[0] = 2.0f * fTemp619 - fRec443[1];
			float fTemp620 = fRec444[1] + fSlow906 * fTemp619;
			fRec444[0] = 2.0f * fTemp620 - fRec444[1];
			float fTemp621 = fTemp610 - (fSlow907 * fRec445[1] + fRec446[1]);
			fRec445[0] = fRec445[1] + fSlow912 * fTemp621;
			float fTemp622 = fRec445[1] + fSlow911 * fTemp621;
			fRec446[0] = fRec446[1] + fSlow913 * fTemp622;
			float fTemp623 = ((iSlow382) ? ((iSlow902) ? fTemp610 - fSlow886 * fTemp622 : ((iSlow903) ? fSlow908 * fTemp618 : fSlow905 * fTemp620)) : ((iSlow383) ? fSlow883 * (fSlow883 * fTemp610 + fSlow895 * fTemp617) + fSlow901 * (fRec442[1] + fSlow896 * fTemp617) : ((iSlow384) ? fTemp610 + fSlow884 * fTemp615 + fSlow894 * (fRec440[1] + fSlow888 * fTemp615) : fSlow396 * fTemp611 + fSlow879 * (fSlow882 * fTemp612 + fSlow879 * fTemp613))));
			float fTemp624 = ((iSlow380) ? fTemp623 : ((iSlow380) ? 0.0f : fTemp623));
			float fTemp625 = fTemp624 - fSlow915 * (fSlow378 * fRec447[1] + fSlow915 * (fSlow916 * fRec447[1] + fRec448[1]));
			float fTemp626 = fRec447[1] + fSlow917 * fTemp625;
			fRec447[0] = 2.0f * fTemp626 - fRec447[1];
			float fTemp627 = fRec448[1] + fSlow916 * fTemp626;
			fRec448[0] = 2.0f * fTemp627 - fRec448[1];
			float fTemp628 = fTemp624 - (fSlow925 * fRec449[1] + fRec450[1]);
			fRec449[0] = fRec449[1] + fSlow927 * fTemp628;
			float fTemp629 = fRec449[1] + fSlow926 * fTemp628;
			fRec450[0] = fRec450[1] + fSlow928 * fTemp629;
			float fTemp630 = fTemp624 - (fSlow933 * fRec451[1] + fRec452[1]);
			fRec451[0] = fRec451[1] + fSlow935 * fTemp630;
			float fTemp631 = fRec451[1] + fSlow934 * fTemp630;
			fRec452[0] = fRec452[1] + fSlow936 * fTemp631;
			float fTemp632 = fTemp624 - fSlow946 * (fSlow922 * fRec453[1] + fSlow946 * (fSlow942 * fRec453[1] + fRec454[1]));
			float fTemp633 = fRec453[1] + fSlow945 * fTemp632;
			fRec453[0] = 2.0f * fTemp633 - fRec453[1];
			float fTemp634 = fRec454[1] + fSlow942 * fTemp633;
			fRec454[0] = 2.0f * fTemp634 - fRec454[1];
			float fTemp635 = fTemp624 - (fSlow943 * fRec455[1] + fRec456[1]);
			fRec455[0] = fRec455[1] + fSlow948 * fTemp635;
			float fTemp636 = fRec455[1] + fSlow947 * fTemp635;
			fRec456[0] = fRec456[1] + fSlow949 * fTemp636;
			float fTemp637 = ((iSlow365) ? ((iSlow938) ? fTemp624 - fSlow922 * fTemp636 : ((iSlow939) ? fSlow944 * fTemp632 : fSlow941 * fTemp634)) : ((iSlow366) ? fSlow919 * (fSlow919 * fTemp624 + fSlow931 * fTemp631) + fSlow937 * (fRec452[1] + fSlow932 * fTemp631) : ((iSlow367) ? fTemp624 + fSlow920 * fTemp629 + fSlow930 * (fRec450[1] + fSlow924 * fTemp629) : fSlow379 * fTemp625 + fSlow915 * (fSlow918 * fTemp626 + fSlow915 * fTemp627))));
			float fTemp638 = ((iSlow363) ? fTemp637 : ((iSlow363) ? 0.0f : fTemp637));
			float fTemp639 = fTemp638 - fSlow951 * (fSlow361 * fRec457[1] + fSlow951 * (fSlow952 * fRec457[1] + fRec458[1]));
			float fTemp640 = fRec457[1] + fSlow953 * fTemp639;
			fRec457[0] = 2.0f * fTemp640 - fRec457[1];
			float fTemp641 = fRec458[1] + fSlow952 * fTemp640;
			fRec458[0] = 2.0f * fTemp641 - fRec458[1];
			float fTemp642 = fTemp638 - (fSlow961 * fRec459[1] + fRec460[1]);
			fRec459[0] = fRec459[1] + fSlow963 * fTemp642;
			float fTemp643 = fRec459[1] + fSlow962 * fTemp642;
			fRec460[0] = fRec460[1] + fSlow964 * fTemp643;
			float fTemp644 = fTemp638 - (fSlow969 * fRec461[1] + fRec462[1]);
			fRec461[0] = fRec461[1] + fSlow971 * fTemp644;
			float fTemp645 = fRec461[1] + fSlow970 * fTemp644;
			fRec462[0] = fRec462[1] + fSlow972 * fTemp645;
			float fTemp646 = fTemp638 - fSlow982 * (fSlow958 * fRec463[1] + fSlow982 * (fSlow978 * fRec463[1] + fRec464[1]));
			float fTemp647 = fRec463[1] + fSlow981 * fTemp646;
			fRec463[0] = 2.0f * fTemp647 - fRec463[1];
			float fTemp648 = fRec464[1] + fSlow978 * fTemp647;
			fRec464[0] = 2.0f * fTemp648 - fRec464[1];
			float fTemp649 = fTemp638 - (fSlow979 * fRec465[1] + fRec466[1]);
			fRec465[0] = fRec465[1] + fSlow984 * fTemp649;
			float fTemp650 = fRec465[1] + fSlow983 * fTemp649;
			fRec466[0] = fRec466[1] + fSlow985 * fTemp650;
			float fTemp651 = ((iSlow348) ? ((iSlow974) ? fTemp638 - fSlow958 * fTemp650 : ((iSlow975) ? fSlow980 * fTemp646 : fSlow977 * fTemp648)) : ((iSlow349) ? fSlow955 * (fSlow955 * fTemp638 + fSlow967 * fTemp645) + fSlow973 * (fRec462[1] + fSlow968 * fTemp645) : ((iSlow350) ? fTemp638 + fSlow956 * fTemp643 + fSlow966 * (fRec460[1] + fSlow960 * fTemp643) : fSlow362 * fTemp639 + fSlow951 * (fSlow954 * fTemp640 + fSlow951 * fTemp641))));
			float fTemp652 = ((iSlow346) ? fTemp651 : ((iSlow346) ? 0.0f : fTemp651));
			float fTemp653 = fTemp652 - fSlow987 * (fSlow344 * fRec467[1] + fSlow987 * (fSlow988 * fRec467[1] + fRec468[1]));
			float fTemp654 = fRec467[1] + fSlow989 * fTemp653;
			fRec467[0] = 2.0f * fTemp654 - fRec467[1];
			float fTemp655 = fRec468[1] + fSlow988 * fTemp654;
			fRec468[0] = 2.0f * fTemp655 - fRec468[1];
			float fTemp656 = fTemp652 - (fSlow997 * fRec469[1] + fRec470[1]);
			fRec469[0] = fRec469[1] + fSlow999 * fTemp656;
			float fTemp657 = fRec469[1] + fSlow998 * fTemp656;
			fRec470[0] = fRec470[1] + fSlow1000 * fTemp657;
			float fTemp658 = fTemp652 - (fSlow1005 * fRec471[1] + fRec472[1]);
			fRec471[0] = fRec471[1] + fSlow1007 * fTemp658;
			float fTemp659 = fRec471[1] + fSlow1006 * fTemp658;
			fRec472[0] = fRec472[1] + fSlow1008 * fTemp659;
			float fTemp660 = fTemp652 - fSlow1018 * (fSlow994 * fRec473[1] + fSlow1018 * (fSlow1014 * fRec473[1] + fRec474[1]));
			float fTemp661 = fRec473[1] + fSlow1017 * fTemp660;
			fRec473[0] = 2.0f * fTemp661 - fRec473[1];
			float fTemp662 = fRec474[1] + fSlow1014 * fTemp661;
			fRec474[0] = 2.0f * fTemp662 - fRec474[1];
			float fTemp663 = fTemp652 - (fSlow1015 * fRec475[1] + fRec476[1]);
			fRec475[0] = fRec475[1] + fSlow1020 * fTemp663;
			float fTemp664 = fRec475[1] + fSlow1019 * fTemp663;
			fRec476[0] = fRec476[1] + fSlow1021 * fTemp664;
			float fTemp665 = ((iSlow331) ? ((iSlow1010) ? fTemp652 - fSlow994 * fTemp664 : ((iSlow1011) ? fSlow1016 * fTemp660 : fSlow1013 * fTemp662)) : ((iSlow332) ? fSlow991 * (fSlow991 * fTemp652 + fSlow1003 * fTemp659) + fSlow1009 * (fRec472[1] + fSlow1004 * fTemp659) : ((iSlow333) ? fTemp652 + fSlow992 * fTemp657 + fSlow1002 * (fRec470[1] + fSlow996 * fTemp657) : fSlow345 * fTemp653 + fSlow987 * (fSlow990 * fTemp654 + fSlow987 * fTemp655))));
			float fTemp666 = ((iSlow329) ? fTemp665 : ((iSlow329) ? 0.0f : fTemp665));
			float fTemp667 = fTemp666 - fSlow1023 * (fSlow327 * fRec477[1] + fSlow1023 * (fSlow1024 * fRec477[1] + fRec478[1]));
			float fTemp668 = fRec477[1] + fSlow1025 * fTemp667;
			fRec477[0] = 2.0f * fTemp668 - fRec477[1];
			float fTemp669 = fRec478[1] + fSlow1024 * fTemp668;
			fRec478[0] = 2.0f * fTemp669 - fRec478[1];
			float fTemp670 = fTemp666 - (fSlow1033 * fRec479[1] + fRec480[1]);
			fRec479[0] = fRec479[1] + fSlow1035 * fTemp670;
			float fTemp671 = fRec479[1] + fSlow1034 * fTemp670;
			fRec480[0] = fRec480[1] + fSlow1036 * fTemp671;
			float fTemp672 = fTemp666 - (fSlow1041 * fRec481[1] + fRec482[1]);
			fRec481[0] = fRec481[1] + fSlow1043 * fTemp672;
			float fTemp673 = fRec481[1] + fSlow1042 * fTemp672;
			fRec482[0] = fRec482[1] + fSlow1044 * fTemp673;
			float fTemp674 = fTemp666 - fSlow1054 * (fSlow1030 * fRec483[1] + fSlow1054 * (fSlow1050 * fRec483[1] + fRec484[1]));
			float fTemp675 = fRec483[1] + fSlow1053 * fTemp674;
			fRec483[0] = 2.0f * fTemp675 - fRec483[1];
			float fTemp676 = fRec484[1] + fSlow1050 * fTemp675;
			fRec484[0] = 2.0f * fTemp676 - fRec484[1];
			float fTemp677 = fTemp666 - (fSlow1051 * fRec485[1] + fRec486[1]);
			fRec485[0] = fRec485[1] + fSlow1056 * fTemp677;
			float fTemp678 = fRec485[1] + fSlow1055 * fTemp677;
			fRec486[0] = fRec486[1] + fSlow1057 * fTemp678;
			float fTemp679 = ((iSlow314) ? ((iSlow1046) ? fTemp666 - fSlow1030 * fTemp678 : ((iSlow1047) ? fSlow1052 * fTemp674 : fSlow1049 * fTemp676)) : ((iSlow315) ? fSlow1027 * (fSlow1027 * fTemp666 + fSlow1039 * fTemp673) + fSlow1045 * (fRec482[1] + fSlow1040 * fTemp673) : ((iSlow316) ? fTemp666 + fSlow1028 * fTemp671 + fSlow1038 * (fRec480[1] + fSlow1032 * fTemp671) : fSlow328 * fTemp667 + fSlow1023 * (fSlow1026 * fTemp668 + fSlow1023 * fTemp669))));
			float fTemp680 = ((iSlow312) ? fTemp679 : ((iSlow312) ? 0.0f : fTemp679));
			float fTemp681 = fTemp680 - fSlow1059 * (fSlow310 * fRec487[1] + fSlow1059 * (fSlow1060 * fRec487[1] + fRec488[1]));
			float fTemp682 = fRec487[1] + fSlow1061 * fTemp681;
			fRec487[0] = 2.0f * fTemp682 - fRec487[1];
			float fTemp683 = fRec488[1] + fSlow1060 * fTemp682;
			fRec488[0] = 2.0f * fTemp683 - fRec488[1];
			float fTemp684 = fTemp680 - (fSlow1069 * fRec489[1] + fRec490[1]);
			fRec489[0] = fRec489[1] + fSlow1071 * fTemp684;
			float fTemp685 = fRec489[1] + fSlow1070 * fTemp684;
			fRec490[0] = fRec490[1] + fSlow1072 * fTemp685;
			float fTemp686 = fTemp680 - (fSlow1077 * fRec491[1] + fRec492[1]);
			fRec491[0] = fRec491[1] + fSlow1079 * fTemp686;
			float fTemp687 = fRec491[1] + fSlow1078 * fTemp686;
			fRec492[0] = fRec492[1] + fSlow1080 * fTemp687;
			float fTemp688 = fTemp680 - fSlow1090 * (fSlow1066 * fRec493[1] + fSlow1090 * (fSlow1086 * fRec493[1] + fRec494[1]));
			float fTemp689 = fRec493[1] + fSlow1089 * fTemp688;
			fRec493[0] = 2.0f * fTemp689 - fRec493[1];
			float fTemp690 = fRec494[1] + fSlow1086 * fTemp689;
			fRec494[0] = 2.0f * fTemp690 - fRec494[1];
			float fTemp691 = fTemp680 - (fSlow1087 * fRec495[1] + fRec496[1]);
			fRec495[0] = fRec495[1] + fSlow1092 * fTemp691;
			float fTemp692 = fRec495[1] + fSlow1091 * fTemp691;
			fRec496[0] = fRec496[1] + fSlow1093 * fTemp692;
			float fTemp693 = ((iSlow297) ? ((iSlow1082) ? fTemp680 - fSlow1066 * fTemp692 : ((iSlow1083) ? fSlow1088 * fTemp688 : fSlow1085 * fTemp690)) : ((iSlow298) ? fSlow1063 * (fSlow1063 * fTemp680 + fSlow1075 * fTemp687) + fSlow1081 * (fRec492[1] + fSlow1076 * fTemp687) : ((iSlow299) ? fTemp680 + fSlow1064 * fTemp685 + fSlow1074 * (fRec490[1] + fSlow1068 * fTemp685) : fSlow311 * fTemp681 + fSlow1059 * (fSlow1062 * fTemp682 + fSlow1059 * fTemp683))));
			float fTemp694 = ((iSlow295) ? fTemp693 : ((iSlow295) ? 0.0f : fTemp693));
			float fTemp695 = fTemp694 - fSlow1095 * (fSlow293 * fRec497[1] + fSlow1095 * (fSlow1096 * fRec497[1] + fRec498[1]));
			float fTemp696 = fRec497[1] + fSlow1097 * fTemp695;
			fRec497[0] = 2.0f * fTemp696 - fRec497[1];
			float fTemp697 = fRec498[1] + fSlow1096 * fTemp696;
			fRec498[0] = 2.0f * fTemp697 - fRec498[1];
			float fTemp698 = fTemp694 - (fSlow1105 * fRec499[1] + fRec500[1]);
			fRec499[0] = fRec499[1] + fSlow1107 * fTemp698;
			float fTemp699 = fRec499[1] + fSlow1106 * fTemp698;
			fRec500[0] = fRec500[1] + fSlow1108 * fTemp699;
			float fTemp700 = fTemp694 - (fSlow1113 * fRec501[1] + fRec502[1]);
			fRec501[0] = fRec501[1] + fSlow1115 * fTemp700;
			float fTemp701 = fRec501[1] + fSlow1114 * fTemp700;
			fRec502[0] = fRec502[1] + fSlow1116 * fTemp701;
			float fTemp702 = fTemp694 - fSlow1126 * (fSlow1102 * fRec503[1] + fSlow1126 * (fSlow1122 * fRec503[1] + fRec504[1]));
			float fTemp703 = fRec503[1] + fSlow1125 * fTemp702;
			fRec503[0] = 2.0f * fTemp703 - fRec503[1];
			float fTemp704 = fRec504[1] + fSlow1122 * fTemp703;
			fRec504[0] = 2.0f * fTemp704 - fRec504[1];
			float fTemp705 = fTemp694 - (fSlow1123 * fRec505[1] + fRec506[1]);
			fRec505[0] = fRec505[1] + fSlow1128 * fTemp705;
			float fTemp706 = fRec505[1] + fSlow1127 * fTemp705;
			fRec506[0] = fRec506[1] + fSlow1129 * fTemp706;
			float fTemp707 = ((iSlow280) ? ((iSlow1118) ? fTemp694 - fSlow1102 * fTemp706 : ((iSlow1119) ? fSlow1124 * fTemp702 : fSlow1121 * fTemp704)) : ((iSlow281) ? fSlow1099 * (fSlow1099 * fTemp694 + fSlow1111 * fTemp701) + fSlow1117 * (fRec502[1] + fSlow1112 * fTemp701) : ((iSlow282) ? fTemp694 + fSlow1100 * fTemp699 + fSlow1110 * (fRec500[1] + fSlow1104 * fTemp699) : fSlow294 * fTemp695 + fSlow1095 * (fSlow1098 * fTemp696 + fSlow1095 * fTemp697))));
			float fTemp708 = ((iSlow278) ? fTemp707 : ((iSlow278) ? 0.0f : fTemp707));
			float fTemp709 = fTemp708 - fSlow1131 * (fSlow276 * fRec507[1] + fSlow1131 * (fSlow1132 * fRec507[1] + fRec508[1]));
			float fTemp710 = fRec507[1] + fSlow1133 * fTemp709;
			fRec507[0] = 2.0f * fTemp710 - fRec507[1];
			float fTemp711 = fRec508[1] + fSlow1132 * fTemp710;
			fRec508[0] = 2.0f * fTemp711 - fRec508[1];
			float fTemp712 = fTemp708 - (fSlow1141 * fRec509[1] + fRec510[1]);
			fRec509[0] = fRec509[1] + fSlow1143 * fTemp712;
			float fTemp713 = fRec509[1] + fSlow1142 * fTemp712;
			fRec510[0] = fRec510[1] + fSlow1144 * fTemp713;
			float fTemp714 = fTemp708 - (fSlow1149 * fRec511[1] + fRec512[1]);
			fRec511[0] = fRec511[1] + fSlow1151 * fTemp714;
			float fTemp715 = fRec511[1] + fSlow1150 * fTemp714;
			fRec512[0] = fRec512[1] + fSlow1152 * fTemp715;
			float fTemp716 = fTemp708 - fSlow1162 * (fSlow1138 * fRec513[1] + fSlow1162 * (fSlow1158 * fRec513[1] + fRec514[1]));
			float fTemp717 = fRec513[1] + fSlow1161 * fTemp716;
			fRec513[0] = 2.0f * fTemp717 - fRec513[1];
			float fTemp718 = fRec514[1] + fSlow1158 * fTemp717;
			fRec514[0] = 2.0f * fTemp718 - fRec514[1];
			float fTemp719 = fTemp708 - (fSlow1159 * fRec515[1] + fRec516[1]);
			fRec515[0] = fRec515[1] + fSlow1164 * fTemp719;
			float fTemp720 = fRec515[1] + fSlow1163 * fTemp719;
			fRec516[0] = fRec516[1] + fSlow1165 * fTemp720;
			float fTemp721 = ((iSlow263) ? ((iSlow1154) ? fTemp708 - fSlow1138 * fTemp720 : ((iSlow1155) ? fSlow1160 * fTemp716 : fSlow1157 * fTemp718)) : ((iSlow264) ? fSlow1135 * (fSlow1135 * fTemp708 + fSlow1147 * fTemp715) + fSlow1153 * (fRec512[1] + fSlow1148 * fTemp715) : ((iSlow265) ? fTemp708 + fSlow1136 * fTemp713 + fSlow1146 * (fRec510[1] + fSlow1140 * fTemp713) : fSlow277 * fTemp709 + fSlow1131 * (fSlow1134 * fTemp710 + fSlow1131 * fTemp711))));
			float fTemp722 = ((iSlow261) ? fTemp721 : ((iSlow261) ? 0.0f : fTemp721));
			float fTemp723 = fTemp722 - fSlow1167 * (fSlow259 * fRec517[1] + fSlow1167 * (fSlow1168 * fRec517[1] + fRec518[1]));
			float fTemp724 = fRec517[1] + fSlow1169 * fTemp723;
			fRec517[0] = 2.0f * fTemp724 - fRec517[1];
			float fTemp725 = fRec518[1] + fSlow1168 * fTemp724;
			fRec518[0] = 2.0f * fTemp725 - fRec518[1];
			float fTemp726 = fTemp722 - (fSlow1177 * fRec519[1] + fRec520[1]);
			fRec519[0] = fRec519[1] + fSlow1179 * fTemp726;
			float fTemp727 = fRec519[1] + fSlow1178 * fTemp726;
			fRec520[0] = fRec520[1] + fSlow1180 * fTemp727;
			float fTemp728 = fTemp722 - (fSlow1185 * fRec521[1] + fRec522[1]);
			fRec521[0] = fRec521[1] + fSlow1187 * fTemp728;
			float fTemp729 = fRec521[1] + fSlow1186 * fTemp728;
			fRec522[0] = fRec522[1] + fSlow1188 * fTemp729;
			float fTemp730 = fTemp722 - fSlow1198 * (fSlow1174 * fRec523[1] + fSlow1198 * (fSlow1194 * fRec523[1] + fRec524[1]));
			float fTemp731 = fRec523[1] + fSlow1197 * fTemp730;
			fRec523[0] = 2.0f * fTemp731 - fRec523[1];
			float fTemp732 = fRec524[1] + fSlow1194 * fTemp731;
			fRec524[0] = 2.0f * fTemp732 - fRec524[1];
			float fTemp733 = fTemp722 - (fSlow1195 * fRec525[1] + fRec526[1]);
			fRec525[0] = fRec525[1] + fSlow1200 * fTemp733;
			float fTemp734 = fRec525[1] + fSlow1199 * fTemp733;
			fRec526[0] = fRec526[1] + fSlow1201 * fTemp734;
			float fTemp735 = ((iSlow246) ? ((iSlow1190) ? fTemp722 - fSlow1174 * fTemp734 : ((iSlow1191) ? fSlow1196 * fTemp730 : fSlow1193 * fTemp732)) : ((iSlow247) ? fSlow1171 * (fSlow1171 * fTemp722 + fSlow1183 * fTemp729) + fSlow1189 * (fRec522[1] + fSlow1184 * fTemp729) : ((iSlow248) ? fTemp722 + fSlow1172 * fTemp727 + fSlow1182 * (fRec520[1] + fSlow1176 * fTemp727) : fSlow260 * fTemp723 + fSlow1167 * (fSlow1170 * fTemp724 + fSlow1167 * fTemp725))));
			float fTemp736 = ((iSlow244) ? fTemp735 : ((iSlow244) ? 0.0f : fTemp735));
			float fTemp737 = fTemp736 - fSlow1203 * (fSlow242 * fRec527[1] + fSlow1203 * (fSlow1204 * fRec527[1] + fRec528[1]));
			float fTemp738 = fRec527[1] + fSlow1205 * fTemp737;
			fRec527[0] = 2.0f * fTemp738 - fRec527[1];
			float fTemp739 = fRec528[1] + fSlow1204 * fTemp738;
			fRec528[0] = 2.0f * fTemp739 - fRec528[1];
			float fTemp740 = fTemp736 - (fSlow1213 * fRec529[1] + fRec530[1]);
			fRec529[0] = fRec529[1] + fSlow1215 * fTemp740;
			float fTemp741 = fRec529[1] + fSlow1214 * fTemp740;
			fRec530[0] = fRec530[1] + fSlow1216 * fTemp741;
			float fTemp742 = fTemp736 - (fSlow1221 * fRec531[1] + fRec532[1]);
			fRec531[0] = fRec531[1] + fSlow1223 * fTemp742;
			float fTemp743 = fRec531[1] + fSlow1222 * fTemp742;
			fRec532[0] = fRec532[1] + fSlow1224 * fTemp743;
			float fTemp744 = fTemp736 - fSlow1234 * (fSlow1210 * fRec533[1] + fSlow1234 * (fSlow1230 * fRec533[1] + fRec534[1]));
			float fTemp745 = fRec533[1] + fSlow1233 * fTemp744;
			fRec533[0] = 2.0f * fTemp745 - fRec533[1];
			float fTemp746 = fRec534[1] + fSlow1230 * fTemp745;
			fRec534[0] = 2.0f * fTemp746 - fRec534[1];
			float fTemp747 = fTemp736 - (fSlow1231 * fRec535[1] + fRec536[1]);
			fRec535[0] = fRec535[1] + fSlow1236 * fTemp747;
			float fTemp748 = fRec535[1] + fSlow1235 * fTemp747;
			fRec536[0] = fRec536[1] + fSlow1237 * fTemp748;
			float fTemp749 = ((iSlow229) ? ((iSlow1226) ? fTemp736 - fSlow1210 * fTemp748 : ((iSlow1227) ? fSlow1232 * fTemp744 : fSlow1229 * fTemp746)) : ((iSlow230) ? fSlow1207 * (fSlow1207 * fTemp736 + fSlow1219 * fTemp743) + fSlow1225 * (fRec532[1] + fSlow1220 * fTemp743) : ((iSlow231) ? fTemp736 + fSlow1208 * fTemp741 + fSlow1218 * (fRec530[1] + fSlow1212 * fTemp741) : fSlow243 * fTemp737 + fSlow1203 * (fSlow1206 * fTemp738 + fSlow1203 * fTemp739))));
			float fTemp750 = ((iSlow227) ? fTemp749 : ((iSlow227) ? 0.0f : fTemp749));
			float fTemp751 = fTemp750 - fSlow1239 * (fSlow225 * fRec537[1] + fSlow1239 * (fSlow1240 * fRec537[1] + fRec538[1]));
			float fTemp752 = fRec537[1] + fSlow1241 * fTemp751;
			fRec537[0] = 2.0f * fTemp752 - fRec537[1];
			float fTemp753 = fRec538[1] + fSlow1240 * fTemp752;
			fRec538[0] = 2.0f * fTemp753 - fRec538[1];
			float fTemp754 = fTemp750 - (fSlow1249 * fRec539[1] + fRec540[1]);
			fRec539[0] = fRec539[1] + fSlow1251 * fTemp754;
			float fTemp755 = fRec539[1] + fSlow1250 * fTemp754;
			fRec540[0] = fRec540[1] + fSlow1252 * fTemp755;
			float fTemp756 = fTemp750 - (fSlow1257 * fRec541[1] + fRec542[1]);
			fRec541[0] = fRec541[1] + fSlow1259 * fTemp756;
			float fTemp757 = fRec541[1] + fSlow1258 * fTemp756;
			fRec542[0] = fRec542[1] + fSlow1260 * fTemp757;
			float fTemp758 = fTemp750 - fSlow1270 * (fSlow1246 * fRec543[1] + fSlow1270 * (fSlow1266 * fRec543[1] + fRec544[1]));
			float fTemp759 = fRec543[1] + fSlow1269 * fTemp758;
			fRec543[0] = 2.0f * fTemp759 - fRec543[1];
			float fTemp760 = fRec544[1] + fSlow1266 * fTemp759;
			fRec544[0] = 2.0f * fTemp760 - fRec544[1];
			float fTemp761 = fTemp750 - (fSlow1267 * fRec545[1] + fRec546[1]);
			fRec545[0] = fRec545[1] + fSlow1272 * fTemp761;
			float fTemp762 = fRec545[1] + fSlow1271 * fTemp761;
			fRec546[0] = fRec546[1] + fSlow1273 * fTemp762;
			float fTemp763 = ((iSlow212) ? ((iSlow1262) ? fTemp750 - fSlow1246 * fTemp762 : ((iSlow1263) ? fSlow1268 * fTemp758 : fSlow1265 * fTemp760)) : ((iSlow213) ? fSlow1243 * (fSlow1243 * fTemp750 + fSlow1255 * fTemp757) + fSlow1261 * (fRec542[1] + fSlow1256 * fTemp757) : ((iSlow214) ? fTemp750 + fSlow1244 * fTemp755 + fSlow1254 * (fRec540[1] + fSlow1248 * fTemp755) : fSlow226 * fTemp751 + fSlow1239 * (fSlow1242 * fTemp752 + fSlow1239 * fTemp753))));
			float fTemp764 = ((iSlow210) ? fTemp763 : ((iSlow210) ? 0.0f : fTemp763));
			float fTemp765 = fTemp764 - fSlow1275 * (fSlow208 * fRec547[1] + fSlow1275 * (fSlow1276 * fRec547[1] + fRec548[1]));
			float fTemp766 = fRec547[1] + fSlow1277 * fTemp765;
			fRec547[0] = 2.0f * fTemp766 - fRec547[1];
			float fTemp767 = fRec548[1] + fSlow1276 * fTemp766;
			fRec548[0] = 2.0f * fTemp767 - fRec548[1];
			float fTemp768 = fTemp764 - (fSlow1285 * fRec549[1] + fRec550[1]);
			fRec549[0] = fRec549[1] + fSlow1287 * fTemp768;
			float fTemp769 = fRec549[1] + fSlow1286 * fTemp768;
			fRec550[0] = fRec550[1] + fSlow1288 * fTemp769;
			float fTemp770 = fTemp764 - (fSlow1293 * fRec551[1] + fRec552[1]);
			fRec551[0] = fRec551[1] + fSlow1295 * fTemp770;
			float fTemp771 = fRec551[1] + fSlow1294 * fTemp770;
			fRec552[0] = fRec552[1] + fSlow1296 * fTemp771;
			float fTemp772 = fTemp764 - fSlow1306 * (fSlow1282 * fRec553[1] + fSlow1306 * (fSlow1302 * fRec553[1] + fRec554[1]));
			float fTemp773 = fRec553[1] + fSlow1305 * fTemp772;
			fRec553[0] = 2.0f * fTemp773 - fRec553[1];
			float fTemp774 = fRec554[1] + fSlow1302 * fTemp773;
			fRec554[0] = 2.0f * fTemp774 - fRec554[1];
			float fTemp775 = fTemp764 - (fSlow1303 * fRec555[1] + fRec556[1]);
			fRec555[0] = fRec555[1] + fSlow1308 * fTemp775;
			float fTemp776 = fRec555[1] + fSlow1307 * fTemp775;
			fRec556[0] = fRec556[1] + fSlow1309 * fTemp776;
			float fTemp777 = ((iSlow195) ? ((iSlow1298) ? fTemp764 - fSlow1282 * fTemp776 : ((iSlow1299) ? fSlow1304 * fTemp772 : fSlow1301 * fTemp774)) : ((iSlow196) ? fSlow1279 * (fSlow1279 * fTemp764 + fSlow1291 * fTemp771) + fSlow1297 * (fRec552[1] + fSlow1292 * fTemp771) : ((iSlow197) ? fTemp764 + fSlow1280 * fTemp769 + fSlow1290 * (fRec550[1] + fSlow1284 * fTemp769) : fSlow209 * fTemp765 + fSlow1275 * (fSlow1278 * fTemp766 + fSlow1275 * fTemp767))));
			float fTemp778 = ((iSlow193) ? fTemp777 : ((iSlow193) ? 0.0f : fTemp777));
			float fTemp779 = fTemp778 - fSlow1311 * (fSlow191 * fRec557[1] + fSlow1311 * (fSlow1312 * fRec557[1] + fRec558[1]));
			float fTemp780 = fRec557[1] + fSlow1313 * fTemp779;
			fRec557[0] = 2.0f * fTemp780 - fRec557[1];
			float fTemp781 = fRec558[1] + fSlow1312 * fTemp780;
			fRec558[0] = 2.0f * fTemp781 - fRec558[1];
			float fTemp782 = fTemp778 - (fSlow1321 * fRec559[1] + fRec560[1]);
			fRec559[0] = fRec559[1] + fSlow1323 * fTemp782;
			float fTemp783 = fRec559[1] + fSlow1322 * fTemp782;
			fRec560[0] = fRec560[1] + fSlow1324 * fTemp783;
			float fTemp784 = fTemp778 - (fSlow1329 * fRec561[1] + fRec562[1]);
			fRec561[0] = fRec561[1] + fSlow1331 * fTemp784;
			float fTemp785 = fRec561[1] + fSlow1330 * fTemp784;
			fRec562[0] = fRec562[1] + fSlow1332 * fTemp785;
			float fTemp786 = fTemp778 - fSlow1342 * (fSlow1318 * fRec563[1] + fSlow1342 * (fSlow1338 * fRec563[1] + fRec564[1]));
			float fTemp787 = fRec563[1] + fSlow1341 * fTemp786;
			fRec563[0] = 2.0f * fTemp787 - fRec563[1];
			float fTemp788 = fRec564[1] + fSlow1338 * fTemp787;
			fRec564[0] = 2.0f * fTemp788 - fRec564[1];
			float fTemp789 = fTemp778 - (fSlow1339 * fRec565[1] + fRec566[1]);
			fRec565[0] = fRec565[1] + fSlow1344 * fTemp789;
			float fTemp790 = fRec565[1] + fSlow1343 * fTemp789;
			fRec566[0] = fRec566[1] + fSlow1345 * fTemp790;
			float fTemp791 = ((iSlow178) ? ((iSlow1334) ? fTemp778 - fSlow1318 * fTemp790 : ((iSlow1335) ? fSlow1340 * fTemp786 : fSlow1337 * fTemp788)) : ((iSlow179) ? fSlow1315 * (fSlow1315 * fTemp778 + fSlow1327 * fTemp785) + fSlow1333 * (fRec562[1] + fSlow1328 * fTemp785) : ((iSlow180) ? fTemp778 + fSlow1316 * fTemp783 + fSlow1326 * (fRec560[1] + fSlow1320 * fTemp783) : fSlow192 * fTemp779 + fSlow1311 * (fSlow1314 * fTemp780 + fSlow1311 * fTemp781))));
			float fTemp792 = ((iSlow176) ? fTemp791 : ((iSlow176) ? 0.0f : fTemp791));
			float fTemp793 = fTemp792 - fSlow1347 * (fSlow174 * fRec567[1] + fSlow1347 * (fSlow1348 * fRec567[1] + fRec568[1]));
			float fTemp794 = fRec567[1] + fSlow1349 * fTemp793;
			fRec567[0] = 2.0f * fTemp794 - fRec567[1];
			float fTemp795 = fRec568[1] + fSlow1348 * fTemp794;
			fRec568[0] = 2.0f * fTemp795 - fRec568[1];
			float fTemp796 = fTemp792 - (fSlow1357 * fRec569[1] + fRec570[1]);
			fRec569[0] = fRec569[1] + fSlow1359 * fTemp796;
			float fTemp797 = fRec569[1] + fSlow1358 * fTemp796;
			fRec570[0] = fRec570[1] + fSlow1360 * fTemp797;
			float fTemp798 = fTemp792 - (fSlow1365 * fRec571[1] + fRec572[1]);
			fRec571[0] = fRec571[1] + fSlow1367 * fTemp798;
			float fTemp799 = fRec571[1] + fSlow1366 * fTemp798;
			fRec572[0] = fRec572[1] + fSlow1368 * fTemp799;
			float fTemp800 = fTemp792 - fSlow1378 * (fSlow1354 * fRec573[1] + fSlow1378 * (fSlow1374 * fRec573[1] + fRec574[1]));
			float fTemp801 = fRec573[1] + fSlow1377 * fTemp800;
			fRec573[0] = 2.0f * fTemp801 - fRec573[1];
			float fTemp802 = fRec574[1] + fSlow1374 * fTemp801;
			fRec574[0] = 2.0f * fTemp802 - fRec574[1];
			float fTemp803 = fTemp792 - (fSlow1375 * fRec575[1] + fRec576[1]);
			fRec575[0] = fRec575[1] + fSlow1380 * fTemp803;
			float fTemp804 = fRec575[1] + fSlow1379 * fTemp803;
			fRec576[0] = fRec576[1] + fSlow1381 * fTemp804;
			float fTemp805 = ((iSlow161) ? ((iSlow1370) ? fTemp792 - fSlow1354 * fTemp804 : ((iSlow1371) ? fSlow1376 * fTemp800 : fSlow1373 * fTemp802)) : ((iSlow162) ? fSlow1351 * (fSlow1351 * fTemp792 + fSlow1363 * fTemp799) + fSlow1369 * (fRec572[1] + fSlow1364 * fTemp799) : ((iSlow163) ? fTemp792 + fSlow1352 * fTemp797 + fSlow1362 * (fRec570[1] + fSlow1356 * fTemp797) : fSlow175 * fTemp793 + fSlow1347 * (fSlow1350 * fTemp794 + fSlow1347 * fTemp795))));
			float fTemp806 = ((iSlow159) ? fTemp805 : ((iSlow159) ? 0.0f : fTemp805));
			float fTemp807 = fTemp806 - fSlow1383 * (fSlow157 * fRec577[1] + fSlow1383 * (fSlow1384 * fRec577[1] + fRec578[1]));
			float fTemp808 = fRec577[1] + fSlow1385 * fTemp807;
			fRec577[0] = 2.0f * fTemp808 - fRec577[1];
			float fTemp809 = fRec578[1] + fSlow1384 * fTemp808;
			fRec578[0] = 2.0f * fTemp809 - fRec578[1];
			float fTemp810 = fTemp806 - (fSlow1393 * fRec579[1] + fRec580[1]);
			fRec579[0] = fRec579[1] + fSlow1395 * fTemp810;
			float fTemp811 = fRec579[1] + fSlow1394 * fTemp810;
			fRec580[0] = fRec580[1] + fSlow1396 * fTemp811;
			float fTemp812 = fTemp806 - (fSlow1401 * fRec581[1] + fRec582[1]);
			fRec581[0] = fRec581[1] + fSlow1403 * fTemp812;
			float fTemp813 = fRec581[1] + fSlow1402 * fTemp812;
			fRec582[0] = fRec582[1] + fSlow1404 * fTemp813;
			float fTemp814 = fTemp806 - fSlow1414 * (fSlow1390 * fRec583[1] + fSlow1414 * (fSlow1410 * fRec583[1] + fRec584[1]));
			float fTemp815 = fRec583[1] + fSlow1413 * fTemp814;
			fRec583[0] = 2.0f * fTemp815 - fRec583[1];
			float fTemp816 = fRec584[1] + fSlow1410 * fTemp815;
			fRec584[0] = 2.0f * fTemp816 - fRec584[1];
			float fTemp817 = fTemp806 - (fSlow1411 * fRec585[1] + fRec586[1]);
			fRec585[0] = fRec585[1] + fSlow1416 * fTemp817;
			float fTemp818 = fRec585[1] + fSlow1415 * fTemp817;
			fRec586[0] = fRec586[1] + fSlow1417 * fTemp818;
			float fTemp819 = ((iSlow144) ? ((iSlow1406) ? fTemp806 - fSlow1390 * fTemp818 : ((iSlow1407) ? fSlow1412 * fTemp814 : fSlow1409 * fTemp816)) : ((iSlow145) ? fSlow1387 * (fSlow1387 * fTemp806 + fSlow1399 * fTemp813) + fSlow1405 * (fRec582[1] + fSlow1400 * fTemp813) : ((iSlow146) ? fTemp806 + fSlow1388 * fTemp811 + fSlow1398 * (fRec580[1] + fSlow1392 * fTemp811) : fSlow158 * fTemp807 + fSlow1383 * (fSlow1386 * fTemp808 + fSlow1383 * fTemp809))));
			float fTemp820 = ((iSlow142) ? fTemp819 : ((iSlow142) ? 0.0f : fTemp819));
			float fTemp821 = fTemp820 - fSlow1419 * (fSlow140 * fRec587[1] + fSlow1419 * (fSlow1420 * fRec587[1] + fRec588[1]));
			float fTemp822 = fRec587[1] + fSlow1421 * fTemp821;
			fRec587[0] = 2.0f * fTemp822 - fRec587[1];
			float fTemp823 = fRec588[1] + fSlow1420 * fTemp822;
			fRec588[0] = 2.0f * fTemp823 - fRec588[1];
			float fTemp824 = fTemp820 - (fSlow1429 * fRec589[1] + fRec590[1]);
			fRec589[0] = fRec589[1] + fSlow1431 * fTemp824;
			float fTemp825 = fRec589[1] + fSlow1430 * fTemp824;
			fRec590[0] = fRec590[1] + fSlow1432 * fTemp825;
			float fTemp826 = fTemp820 - (fSlow1437 * fRec591[1] + fRec592[1]);
			fRec591[0] = fRec591[1] + fSlow1439 * fTemp826;
			float fTemp827 = fRec591[1] + fSlow1438 * fTemp826;
			fRec592[0] = fRec592[1] + fSlow1440 * fTemp827;
			float fTemp828 = fTemp820 - fSlow1450 * (fSlow1426 * fRec593[1] + fSlow1450 * (fSlow1446 * fRec593[1] + fRec594[1]));
			float fTemp829 = fRec593[1] + fSlow1449 * fTemp828;
			fRec593[0] = 2.0f * fTemp829 - fRec593[1];
			float fTemp830 = fRec594[1] + fSlow1446 * fTemp829;
			fRec594[0] = 2.0f * fTemp830 - fRec594[1];
			float fTemp831 = fTemp820 - (fSlow1447 * fRec595[1] + fRec596[1]);
			fRec595[0] = fRec595[1] + fSlow1452 * fTemp831;
			float fTemp832 = fRec595[1] + fSlow1451 * fTemp831;
			fRec596[0] = fRec596[1] + fSlow1453 * fTemp832;
			float fTemp833 = ((iSlow127) ? ((iSlow1442) ? fTemp820 - fSlow1426 * fTemp832 : ((iSlow1443) ? fSlow1448 * fTemp828 : fSlow1445 * fTemp830)) : ((iSlow128) ? fSlow1423 * (fSlow1423 * fTemp820 + fSlow1435 * fTemp827) + fSlow1441 * (fRec592[1] + fSlow1436 * fTemp827) : ((iSlow129) ? fTemp820 + fSlow1424 * fTemp825 + fSlow1434 * (fRec590[1] + fSlow1428 * fTemp825) : fSlow141 * fTemp821 + fSlow1419 * (fSlow1422 * fTemp822 + fSlow1419 * fTemp823))));
			float fTemp834 = ((iSlow125) ? fTemp833 : ((iSlow125) ? 0.0f : fTemp833));
			float fTemp835 = fTemp834 - fSlow1455 * (fSlow123 * fRec597[1] + fSlow1455 * (fSlow1456 * fRec597[1] + fRec598[1]));
			float fTemp836 = fRec597[1] + fSlow1457 * fTemp835;
			fRec597[0] = 2.0f * fTemp836 - fRec597[1];
			float fTemp837 = fRec598[1] + fSlow1456 * fTemp836;
			fRec598[0] = 2.0f * fTemp837 - fRec598[1];
			float fTemp838 = fTemp834 - (fSlow1465 * fRec599[1] + fRec600[1]);
			fRec599[0] = fRec599[1] + fSlow1467 * fTemp838;
			float fTemp839 = fRec599[1] + fSlow1466 * fTemp838;
			fRec600[0] = fRec600[1] + fSlow1468 * fTemp839;
			float fTemp840 = fTemp834 - (fSlow1473 * fRec601[1] + fRec602[1]);
			fRec601[0] = fRec601[1] + fSlow1475 * fTemp840;
			float fTemp841 = fRec601[1] + fSlow1474 * fTemp840;
			fRec602[0] = fRec602[1] + fSlow1476 * fTemp841;
			float fTemp842 = fTemp834 - fSlow1486 * (fSlow1462 * fRec603[1] + fSlow1486 * (fSlow1482 * fRec603[1] + fRec604[1]));
			float fTemp843 = fRec603[1] + fSlow1485 * fTemp842;
			fRec603[0] = 2.0f * fTemp843 - fRec603[1];
			float fTemp844 = fRec604[1] + fSlow1482 * fTemp843;
			fRec604[0] = 2.0f * fTemp844 - fRec604[1];
			float fTemp845 = fTemp834 - (fSlow1483 * fRec605[1] + fRec606[1]);
			fRec605[0] = fRec605[1] + fSlow1488 * fTemp845;
			float fTemp846 = fRec605[1] + fSlow1487 * fTemp845;
			fRec606[0] = fRec606[1] + fSlow1489 * fTemp846;
			float fTemp847 = ((iSlow110) ? ((iSlow1478) ? fTemp834 - fSlow1462 * fTemp846 : ((iSlow1479) ? fSlow1484 * fTemp842 : fSlow1481 * fTemp844)) : ((iSlow111) ? fSlow1459 * (fSlow1459 * fTemp834 + fSlow1471 * fTemp841) + fSlow1477 * (fRec602[1] + fSlow1472 * fTemp841) : ((iSlow112) ? fTemp834 + fSlow1460 * fTemp839 + fSlow1470 * (fRec600[1] + fSlow1464 * fTemp839) : fSlow124 * fTemp835 + fSlow1455 * (fSlow1458 * fTemp836 + fSlow1455 * fTemp837))));
			float fTemp848 = ((iSlow108) ? fTemp847 : ((iSlow108) ? 0.0f : fTemp847));
			float fTemp849 = fTemp848 - fSlow1491 * (fSlow106 * fRec607[1] + fSlow1491 * (fSlow1492 * fRec607[1] + fRec608[1]));
			float fTemp850 = fRec607[1] + fSlow1493 * fTemp849;
			fRec607[0] = 2.0f * fTemp850 - fRec607[1];
			float fTemp851 = fRec608[1] + fSlow1492 * fTemp850;
			fRec608[0] = 2.0f * fTemp851 - fRec608[1];
			float fTemp852 = fTemp848 - (fSlow1501 * fRec609[1] + fRec610[1]);
			fRec609[0] = fRec609[1] + fSlow1503 * fTemp852;
			float fTemp853 = fRec609[1] + fSlow1502 * fTemp852;
			fRec610[0] = fRec610[1] + fSlow1504 * fTemp853;
			float fTemp854 = fTemp848 - (fSlow1509 * fRec611[1] + fRec612[1]);
			fRec611[0] = fRec611[1] + fSlow1511 * fTemp854;
			float fTemp855 = fRec611[1] + fSlow1510 * fTemp854;
			fRec612[0] = fRec612[1] + fSlow1512 * fTemp855;
			float fTemp856 = fTemp848 - fSlow1522 * (fSlow1498 * fRec613[1] + fSlow1522 * (fSlow1518 * fRec613[1] + fRec614[1]));
			float fTemp857 = fRec613[1] + fSlow1521 * fTemp856;
			fRec613[0] = 2.0f * fTemp857 - fRec613[1];
			float fTemp858 = fRec614[1] + fSlow1518 * fTemp857;
			fRec614[0] = 2.0f * fTemp858 - fRec614[1];
			float fTemp859 = fTemp848 - (fSlow1519 * fRec615[1] + fRec616[1]);
			fRec615[0] = fRec615[1] + fSlow1524 * fTemp859;
			float fTemp860 = fRec615[1] + fSlow1523 * fTemp859;
			fRec616[0] = fRec616[1] + fSlow1525 * fTemp860;
			float fTemp861 = ((iSlow93) ? ((iSlow1514) ? fTemp848 - fSlow1498 * fTemp860 : ((iSlow1515) ? fSlow1520 * fTemp856 : fSlow1517 * fTemp858)) : ((iSlow94) ? fSlow1495 * (fSlow1495 * fTemp848 + fSlow1507 * fTemp855) + fSlow1513 * (fRec612[1] + fSlow1508 * fTemp855) : ((iSlow95) ? fTemp848 + fSlow1496 * fTemp853 + fSlow1506 * (fRec610[1] + fSlow1500 * fTemp853) : fSlow107 * fTemp849 + fSlow1491 * (fSlow1494 * fTemp850 + fSlow1491 * fTemp851))));
			float fTemp862 = ((iSlow91) ? fTemp861 : ((iSlow91) ? 0.0f : fTemp861));
			float fTemp863 = fTemp862 - fSlow1527 * (fSlow89 * fRec617[1] + fSlow1527 * (fSlow1528 * fRec617[1] + fRec618[1]));
			float fTemp864 = fRec617[1] + fSlow1529 * fTemp863;
			fRec617[0] = 2.0f * fTemp864 - fRec617[1];
			float fTemp865 = fRec618[1] + fSlow1528 * fTemp864;
			fRec618[0] = 2.0f * fTemp865 - fRec618[1];
			float fTemp866 = fTemp862 - (fSlow1537 * fRec619[1] + fRec620[1]);
			fRec619[0] = fRec619[1] + fSlow1539 * fTemp866;
			float fTemp867 = fRec619[1] + fSlow1538 * fTemp866;
			fRec620[0] = fRec620[1] + fSlow1540 * fTemp867;
			float fTemp868 = fTemp862 - (fSlow1545 * fRec621[1] + fRec622[1]);
			fRec621[0] = fRec621[1] + fSlow1547 * fTemp868;
			float fTemp869 = fRec621[1] + fSlow1546 * fTemp868;
			fRec622[0] = fRec622[1] + fSlow1548 * fTemp869;
			float fTemp870 = fTemp862 - fSlow1558 * (fSlow1534 * fRec623[1] + fSlow1558 * (fSlow1554 * fRec623[1] + fRec624[1]));
			float fTemp871 = fRec623[1] + fSlow1557 * fTemp870;
			fRec623[0] = 2.0f * fTemp871 - fRec623[1];
			float fTemp872 = fRec624[1] + fSlow1554 * fTemp871;
			fRec624[0] = 2.0f * fTemp872 - fRec624[1];
			float fTemp873 = fTemp862 - (fSlow1555 * fRec625[1] + fRec626[1]);
			fRec625[0] = fRec625[1] + fSlow1560 * fTemp873;
			float fTemp874 = fRec625[1] + fSlow1559 * fTemp873;
			fRec626[0] = fRec626[1] + fSlow1561 * fTemp874;
			float fTemp875 = ((iSlow76) ? ((iSlow1550) ? fTemp862 - fSlow1534 * fTemp874 : ((iSlow1551) ? fSlow1556 * fTemp870 : fSlow1553 * fTemp872)) : ((iSlow77) ? fSlow1531 * (fSlow1531 * fTemp862 + fSlow1543 * fTemp869) + fSlow1549 * (fRec622[1] + fSlow1544 * fTemp869) : ((iSlow78) ? fTemp862 + fSlow1532 * fTemp867 + fSlow1542 * (fRec620[1] + fSlow1536 * fTemp867) : fSlow90 * fTemp863 + fSlow1527 * (fSlow1530 * fTemp864 + fSlow1527 * fTemp865))));
			float fTemp876 = ((iSlow74) ? fTemp875 : ((iSlow74) ? 0.0f : fTemp875));
			float fTemp877 = fTemp876 - fSlow1563 * (fSlow72 * fRec627[1] + fSlow1563 * (fSlow1564 * fRec627[1] + fRec628[1]));
			float fTemp878 = fRec627[1] + fSlow1565 * fTemp877;
			fRec627[0] = 2.0f * fTemp878 - fRec627[1];
			float fTemp879 = fRec628[1] + fSlow1564 * fTemp878;
			fRec628[0] = 2.0f * fTemp879 - fRec628[1];
			float fTemp880 = fTemp876 - (fSlow1573 * fRec629[1] + fRec630[1]);
			fRec629[0] = fRec629[1] + fSlow1575 * fTemp880;
			float fTemp881 = fRec629[1] + fSlow1574 * fTemp880;
			fRec630[0] = fRec630[1] + fSlow1576 * fTemp881;
			float fTemp882 = fTemp876 - (fSlow1581 * fRec631[1] + fRec632[1]);
			fRec631[0] = fRec631[1] + fSlow1583 * fTemp882;
			float fTemp883 = fRec631[1] + fSlow1582 * fTemp882;
			fRec632[0] = fRec632[1] + fSlow1584 * fTemp883;
			float fTemp884 = fTemp876 - fSlow1594 * (fSlow1570 * fRec633[1] + fSlow1594 * (fSlow1590 * fRec633[1] + fRec634[1]));
			float fTemp885 = fRec633[1] + fSlow1593 * fTemp884;
			fRec633[0] = 2.0f * fTemp885 - fRec633[1];
			float fTemp886 = fRec634[1] + fSlow1590 * fTemp885;
			fRec634[0] = 2.0f * fTemp886 - fRec634[1];
			float fTemp887 = fTemp876 - (fSlow1591 * fRec635[1] + fRec636[1]);
			fRec635[0] = fRec635[1] + fSlow1596 * fTemp887;
			float fTemp888 = fRec635[1] + fSlow1595 * fTemp887;
			fRec636[0] = fRec636[1] + fSlow1597 * fTemp888;
			float fTemp889 = ((iSlow59) ? ((iSlow1586) ? fTemp876 - fSlow1570 * fTemp888 : ((iSlow1587) ? fSlow1592 * fTemp884 : fSlow1589 * fTemp886)) : ((iSlow60) ? fSlow1567 * (fSlow1567 * fTemp876 + fSlow1579 * fTemp883) + fSlow1585 * (fRec632[1] + fSlow1580 * fTemp883) : ((iSlow61) ? fTemp876 + fSlow1568 * fTemp881 + fSlow1578 * (fRec630[1] + fSlow1572 * fTemp881) : fSlow73 * fTemp877 + fSlow1563 * (fSlow1566 * fTemp878 + fSlow1563 * fTemp879))));
			float fTemp890 = ((iSlow57) ? fTemp889 : ((iSlow57) ? 0.0f : fTemp889));
			float fTemp891 = fTemp890 - fSlow1599 * (fSlow55 * fRec637[1] + fSlow1599 * (fSlow1600 * fRec637[1] + fRec638[1]));
			float fTemp892 = fRec637[1] + fSlow1601 * fTemp891;
			fRec637[0] = 2.0f * fTemp892 - fRec637[1];
			float fTemp893 = fRec638[1] + fSlow1600 * fTemp892;
			fRec638[0] = 2.0f * fTemp893 - fRec638[1];
			float fTemp894 = fTemp890 - (fSlow1609 * fRec639[1] + fRec640[1]);
			fRec639[0] = fRec639[1] + fSlow1611 * fTemp894;
			float fTemp895 = fRec639[1] + fSlow1610 * fTemp894;
			fRec640[0] = fRec640[1] + fSlow1612 * fTemp895;
			float fTemp896 = fTemp890 - (fSlow1617 * fRec641[1] + fRec642[1]);
			fRec641[0] = fRec641[1] + fSlow1619 * fTemp896;
			float fTemp897 = fRec641[1] + fSlow1618 * fTemp896;
			fRec642[0] = fRec642[1] + fSlow1620 * fTemp897;
			float fTemp898 = fTemp890 - fSlow1630 * (fSlow1606 * fRec643[1] + fSlow1630 * (fSlow1626 * fRec643[1] + fRec644[1]));
			float fTemp899 = fRec643[1] + fSlow1629 * fTemp898;
			fRec643[0] = 2.0f * fTemp899 - fRec643[1];
			float fTemp900 = fRec644[1] + fSlow1626 * fTemp899;
			fRec644[0] = 2.0f * fTemp900 - fRec644[1];
			float fTemp901 = fTemp890 - (fSlow1627 * fRec645[1] + fRec646[1]);
			fRec645[0] = fRec645[1] + fSlow1632 * fTemp901;
			float fTemp902 = fRec645[1] + fSlow1631 * fTemp901;
			fRec646[0] = fRec646[1] + fSlow1633 * fTemp902;
			float fTemp903 = ((iSlow42) ? ((iSlow1622) ? fTemp890 - fSlow1606 * fTemp902 : ((iSlow1623) ? fSlow1628 * fTemp898 : fSlow1625 * fTemp900)) : ((iSlow43) ? fSlow1603 * (fSlow1603 * fTemp890 + fSlow1615 * fTemp897) + fSlow1621 * (fRec642[1] + fSlow1616 * fTemp897) : ((iSlow44) ? fTemp890 + fSlow1604 * fTemp895 + fSlow1614 * (fRec640[1] + fSlow1608 * fTemp895) : fSlow56 * fTemp891 + fSlow1599 * (fSlow1602 * fTemp892 + fSlow1599 * fTemp893))));
			float fTemp904 = ((iSlow40) ? fTemp903 : ((iSlow40) ? 0.0f : fTemp903));
			float fTemp905 = fTemp904 - fSlow1635 * (fSlow38 * fRec647[1] + fSlow1635 * (fSlow1636 * fRec647[1] + fRec648[1]));
			float fTemp906 = fRec647[1] + fSlow1637 * fTemp905;
			fRec647[0] = 2.0f * fTemp906 - fRec647[1];
			float fTemp907 = fRec648[1] + fSlow1636 * fTemp906;
			fRec648[0] = 2.0f * fTemp907 - fRec648[1];
			float fTemp908 = fTemp904 - (fSlow1645 * fRec649[1] + fRec650[1]);
			fRec649[0] = fRec649[1] + fSlow1647 * fTemp908;
			float fTemp909 = fRec649[1] + fSlow1646 * fTemp908;
			fRec650[0] = fRec650[1] + fSlow1648 * fTemp909;
			float fTemp910 = fTemp904 - (fSlow1653 * fRec651[1] + fRec652[1]);
			fRec651[0] = fRec651[1] + fSlow1655 * fTemp910;
			float fTemp911 = fRec651[1] + fSlow1654 * fTemp910;
			fRec652[0] = fRec652[1] + fSlow1656 * fTemp911;
			float fTemp912 = fTemp904 - fSlow1666 * (fSlow1642 * fRec653[1] + fSlow1666 * (fSlow1662 * fRec653[1] + fRec654[1]));
			float fTemp913 = fRec653[1] + fSlow1665 * fTemp912;
			fRec653[0] = 2.0f * fTemp913 - fRec653[1];
			float fTemp914 = fRec654[1] + fSlow1662 * fTemp913;
			fRec654[0] = 2.0f * fTemp914 - fRec654[1];
			float fTemp915 = fTemp904 - (fSlow1663 * fRec655[1] + fRec656[1]);
			fRec655[0] = fRec655[1] + fSlow1668 * fTemp915;
			float fTemp916 = fRec655[1] + fSlow1667 * fTemp915;
			fRec656[0] = fRec656[1] + fSlow1669 * fTemp916;
			float fTemp917 = ((iSlow25) ? ((iSlow1658) ? fTemp904 - fSlow1642 * fTemp916 : ((iSlow1659) ? fSlow1664 * fTemp912 : fSlow1661 * fTemp914)) : ((iSlow26) ? fSlow1639 * (fSlow1639 * fTemp904 + fSlow1651 * fTemp911) + fSlow1657 * (fRec652[1] + fSlow1652 * fTemp911) : ((iSlow27) ? fTemp904 + fSlow1640 * fTemp909 + fSlow1650 * (fRec650[1] + fSlow1644 * fTemp909) : fSlow39 * fTemp905 + fSlow1635 * (fSlow1638 * fTemp906 + fSlow1635 * fTemp907))));
			float fTemp918 = ((iSlow23) ? fTemp917 : ((iSlow23) ? 0.0f : fTemp917));
			float fTemp919 = fTemp918 - fSlow1671 * (fSlow21 * fRec657[1] + fSlow1671 * (fSlow1672 * fRec657[1] + fRec658[1]));
			float fTemp920 = fRec657[1] + fSlow1673 * fTemp919;
			fRec657[0] = 2.0f * fTemp920 - fRec657[1];
			float fTemp921 = fRec658[1] + fSlow1672 * fTemp920;
			fRec658[0] = 2.0f * fTemp921 - fRec658[1];
			float fTemp922 = fTemp918 - (fSlow1681 * fRec659[1] + fRec660[1]);
			fRec659[0] = fRec659[1] + fSlow1683 * fTemp922;
			float fTemp923 = fRec659[1] + fSlow1682 * fTemp922;
			fRec660[0] = fRec660[1] + fSlow1684 * fTemp923;
			float fTemp924 = fTemp918 - (fSlow1689 * fRec661[1] + fRec662[1]);
			fRec661[0] = fRec661[1] + fSlow1691 * fTemp924;
			float fTemp925 = fRec661[1] + fSlow1690 * fTemp924;
			fRec662[0] = fRec662[1] + fSlow1692 * fTemp925;
			float fTemp926 = fTemp918 - fSlow1702 * (fSlow1678 * fRec663[1] + fSlow1702 * (fSlow1698 * fRec663[1] + fRec664[1]));
			float fTemp927 = fRec663[1] + fSlow1701 * fTemp926;
			fRec663[0] = 2.0f * fTemp927 - fRec663[1];
			float fTemp928 = fRec664[1] + fSlow1698 * fTemp927;
			fRec664[0] = 2.0f * fTemp928 - fRec664[1];
			float fTemp929 = fTemp918 - (fSlow1699 * fRec665[1] + fRec666[1]);
			fRec665[0] = fRec665[1] + fSlow1704 * fTemp929;
			float fTemp930 = fRec665[1] + fSlow1703 * fTemp929;
			fRec666[0] = fRec666[1] + fSlow1705 * fTemp930;
			float fTemp931 = ((iSlow8) ? ((iSlow1694) ? fTemp918 - fSlow1678 * fTemp930 : ((iSlow1695) ? fSlow1700 * fTemp926 : fSlow1697 * fTemp928)) : ((iSlow9) ? fSlow1675 * (fSlow1675 * fTemp918 + fSlow1687 * fTemp925) + fSlow1693 * (fRec662[1] + fSlow1688 * fTemp925) : ((iSlow10) ? fTemp918 + fSlow1676 * fTemp923 + fSlow1686 * (fRec660[1] + fSlow1680 * fTemp923) : fSlow22 * fTemp919 + fSlow1671 * (fSlow1674 * fTemp920 + fSlow1671 * fTemp921))));
			float fTemp932 = ((iSlow6) ? fTemp931 : ((iSlow6) ? 0.0f : fTemp931));
			float fTemp933 = ((iSlow5) ? 0.0f : fTemp932) - fRec667[1];
			fRec667[0] = fRec667[1] + fConst30 * fTemp933;
			float fTemp934 = fConst25 * fTemp933;
			float fTemp935 = fTemp934 - (fConst22 * fRec345[1] + fRec346[1]);
			fRec345[0] = fRec345[1] + fConst24 * fTemp935;
			float fTemp936 = fRec345[1] + fConst23 * fTemp935;
			fRec346[0] = fRec346[1] + fConst31 * fTemp936;
			float fTemp937 = fRec667[1] + fConst29 * fTemp933 - (fConst22 * fRec668[1] + fRec669[1]);
			fRec668[0] = fRec668[1] + fConst24 * fTemp937;
			float fTemp938 = fRec668[1] + fConst23 * fTemp937;
			fRec669[0] = fRec669[1] + fConst31 * fTemp938;
			float fTemp939 = ((iSlow5) ? fTemp932 : fConst21 * fTemp936 + fTemp934 + fSlow1706 * (fRec669[1] + fConst20 * fTemp938) - fRec346[1]);
			float fTemp940 = ((iSlow3) ? 0.0f : fTemp939) - fRec670[1];
			fRec670[0] = fRec670[1] + fConst33 * fTemp940;
			float fTemp941 = fConst19 * fTemp940;
			float fTemp942 = fTemp941 - (fConst16 * fRec343[1] + fRec344[1]);
			fRec343[0] = fRec343[1] + fConst18 * fTemp942;
			float fTemp943 = fRec343[1] + fConst17 * fTemp942;
			fRec344[0] = fRec344[1] + fConst34 * fTemp943;
			float fTemp944 = fRec670[1] + fConst32 * fTemp940 - (fConst16 * fRec671[1] + fRec672[1]);
			fRec671[0] = fRec671[1] + fConst18 * fTemp944;
			float fTemp945 = fRec671[1] + fConst17 * fTemp944;
			fRec672[0] = fRec672[1] + fConst34 * fTemp945;
			float fTemp946 = fConst15 * fTemp943 + fTemp941 + 1.3335215f * (fRec672[1] + fConst14 * fTemp945) - (fRec344[1] + fRec342[1]);
			fRec342[0] = fRec342[1] + fConst13 * fTemp946;
			float fTemp947 = fRec342[1] + fConst12 * fTemp946 - (fConst8 * fRec340[1] + fRec341[1]);
			fRec340[0] = fRec340[1] + fConst10 * fTemp947;
			float fTemp948 = fRec340[1] + fConst9 * fTemp947;
			fRec341[0] = fRec341[1] + fConst35 * fTemp948;
			float fTemp949 = fConst11 * fTemp946;
			float fTemp950 = fTemp949 - (fConst8 * fRec673[1] + fRec674[1]);
			fRec673[0] = fRec673[1] + fConst10 * fTemp950;
			float fTemp951 = fRec673[1] + fConst9 * fTemp950;
			fRec674[0] = fRec674[1] + fConst35 * fTemp951;
			float fTemp952 = ((iSlow3) ? fTemp939 : fConst7 * fTemp948 + 1.2589254f * (fTemp949 - (fRec674[1] + fConst7 * fTemp951 + fTemp951)) + fRec341[1]);
			float fTemp953 = ((iSlow2) ? 0.0f : fTemp952) - fConst37 * (fConst37 * (fConst38 * fRec675[1] + fRec676[1]) + fConst5 * fRec675[1]);
			float fTemp954 = fRec675[1] + fConst39 * fTemp953;
			fRec675[0] = 2.0f * fTemp954 - fRec675[1];
			float fTemp955 = fRec676[1] + fConst38 * fTemp954;
			fRec676[0] = 2.0f * fTemp955 - fRec676[1];
			float fTemp956 = ((iSlow2) ? fTemp952 : fConst6 * fTemp953 + fConst37 * (fConst37 * fTemp955 + fConst40 * fTemp954));
			float fTemp957 = fTemp956 - fRec677[1];
			fRec677[0] = fRec677[1] + fConst43 * fTemp957;
			float fTemp958 = fRec677[1] + fConst42 * fTemp957;
			float fTemp959 = std::fabs(fTemp958);
			fVec1[0] = fTemp959;
			fRec678[0] = fConst44 * (fRec678[1] + std::min<float>(3.4028235e+38f, fVec1[1] - fTemp959));
			float fTemp960 = fTemp956 + fSlow1707 * fTemp958 * std::max<float>(0.0f, 0.18f - (fTemp959 + fRec678[0]));
			float fTemp961 = ((iSlow1) ? 0.0f : fTemp960);
			float fTemp962 = std::fabs(std::fabs(fTemp482) + std::fabs(fTemp961));
			float fTemp963 = ((fTemp962 > fRec339[1]) ? fConst46 : fConst45);
			fRec339[0] = fTemp962 * (1.0f - fTemp963) + fRec339[1] * fTemp963;
			float fTemp964 = fSlow1708 * std::max<float>(2e+01f * std::log10(std::max<float>(1.1754944e-38f, fRec339[0])) - fSlow1709, 0.0f);
			fVec2[0] = fTemp964;
			fRec679[0] = fConst47 * (fRec679[1] + std::min<float>(3.4028235e+38f, fVec2[1] - fTemp964));
			float fTemp965 = std::pow(1e+01f, 0.05f * (fTemp964 + fRec679[0]));
			float fTemp966 = ((iSlow1) ? fTemp481 : fTemp482 * fTemp965);
			float fTemp967 = ((iSlow0) ? 0.0f : fTemp966);
			fVec3[IOTA0 & 1023] = fTemp967;
			float fTemp968 = ((iSlow1) ? fTemp960 : fTemp961 * fTemp965);
			float fTemp969 = ((iSlow0) ? 0.0f : fTemp968);
			fVec4[IOTA0 & 1023] = fTemp969;
			float fTemp970 = std::fabs(std::max<float>(std::fabs(fTemp967), std::fabs(fTemp969)));
			int iTemp971 = (fTemp970 >= fRec682[1]) | (static_cast<float>(iRec681[1]) >= fConst48);
			iRec681[0] = ((iTemp971) ? 0 : faust_wrap_add(1, iRec681[1]));
			fRec682[0] = ((iTemp971) ? fTemp970 : fRec682[1]);
			fRec683[0] = fConst50 * (fRec683[1] + std::min<float>(3.4028235e+38f, fRec682[1] - fRec682[0]));
			float fTemp972 = std::fabs(fRec682[0] + fRec683[0]);
			fRec680[0] = std::max<float>(fTemp972, fConst51 * fRec680[1] + fConst52 * fTemp972);
			float fTemp973 = std::min<float>(1.0f, 0.8912509f / std::max<float>(fRec680[0], 1.1920929e-07f));
			output0[i0] = static_cast<FAUSTFLOAT>(((iSlow0) ? fTemp966 : std::min<float>(0.8912509f, std::max<float>(-0.8912509f, fVec3[(faust_wrap_sub(IOTA0, iConst49)) & 1023] * fTemp973))));
			output1[i0] = static_cast<FAUSTFLOAT>(((iSlow0) ? fTemp968 : std::min<float>(0.8912509f, std::max<float>(-0.8912509f, fTemp973 * fVec4[(faust_wrap_sub(IOTA0, iConst49)) & 1023]))));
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
			fRec200[1] = fRec200[0];
			fRec201[1] = fRec201[0];
			fRec202[1] = fRec202[0];
			fRec203[1] = fRec203[0];
			fRec204[1] = fRec204[0];
			fRec205[1] = fRec205[0];
			fRec206[1] = fRec206[0];
			fRec207[1] = fRec207[0];
			fRec208[1] = fRec208[0];
			fRec209[1] = fRec209[0];
			fRec210[1] = fRec210[0];
			fRec211[1] = fRec211[0];
			fRec212[1] = fRec212[0];
			fRec213[1] = fRec213[0];
			fRec214[1] = fRec214[0];
			fRec215[1] = fRec215[0];
			fRec216[1] = fRec216[0];
			fRec217[1] = fRec217[0];
			fRec218[1] = fRec218[0];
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
			fRec5[1] = fRec5[0];
			fRec6[1] = fRec6[0];
			fRec328[1] = fRec328[0];
			fRec329[1] = fRec329[0];
			fRec330[1] = fRec330[0];
			fRec3[1] = fRec3[0];
			fRec4[1] = fRec4[0];
			fRec331[1] = fRec331[0];
			fRec332[1] = fRec332[0];
			fRec2[1] = fRec2[0];
			fRec0[1] = fRec0[0];
			fRec1[1] = fRec1[0];
			fRec333[1] = fRec333[0];
			fRec334[1] = fRec334[0];
			fRec335[1] = fRec335[0];
			fRec336[1] = fRec336[0];
			fRec337[1] = fRec337[0];
			fVec0[1] = fVec0[0];
			fRec338[1] = fRec338[0];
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
			fRec412[1] = fRec412[0];
			fRec413[1] = fRec413[0];
			fRec414[1] = fRec414[0];
			fRec415[1] = fRec415[0];
			fRec416[1] = fRec416[0];
			fRec417[1] = fRec417[0];
			fRec418[1] = fRec418[0];
			fRec419[1] = fRec419[0];
			fRec420[1] = fRec420[0];
			fRec421[1] = fRec421[0];
			fRec422[1] = fRec422[0];
			fRec423[1] = fRec423[0];
			fRec424[1] = fRec424[0];
			fRec425[1] = fRec425[0];
			fRec426[1] = fRec426[0];
			fRec427[1] = fRec427[0];
			fRec428[1] = fRec428[0];
			fRec429[1] = fRec429[0];
			fRec430[1] = fRec430[0];
			fRec431[1] = fRec431[0];
			fRec432[1] = fRec432[0];
			fRec433[1] = fRec433[0];
			fRec434[1] = fRec434[0];
			fRec435[1] = fRec435[0];
			fRec436[1] = fRec436[0];
			fRec437[1] = fRec437[0];
			fRec438[1] = fRec438[0];
			fRec439[1] = fRec439[0];
			fRec440[1] = fRec440[0];
			fRec441[1] = fRec441[0];
			fRec442[1] = fRec442[0];
			fRec443[1] = fRec443[0];
			fRec444[1] = fRec444[0];
			fRec445[1] = fRec445[0];
			fRec446[1] = fRec446[0];
			fRec447[1] = fRec447[0];
			fRec448[1] = fRec448[0];
			fRec449[1] = fRec449[0];
			fRec450[1] = fRec450[0];
			fRec451[1] = fRec451[0];
			fRec452[1] = fRec452[0];
			fRec453[1] = fRec453[0];
			fRec454[1] = fRec454[0];
			fRec455[1] = fRec455[0];
			fRec456[1] = fRec456[0];
			fRec457[1] = fRec457[0];
			fRec458[1] = fRec458[0];
			fRec459[1] = fRec459[0];
			fRec460[1] = fRec460[0];
			fRec461[1] = fRec461[0];
			fRec462[1] = fRec462[0];
			fRec463[1] = fRec463[0];
			fRec464[1] = fRec464[0];
			fRec465[1] = fRec465[0];
			fRec466[1] = fRec466[0];
			fRec467[1] = fRec467[0];
			fRec468[1] = fRec468[0];
			fRec469[1] = fRec469[0];
			fRec470[1] = fRec470[0];
			fRec471[1] = fRec471[0];
			fRec472[1] = fRec472[0];
			fRec473[1] = fRec473[0];
			fRec474[1] = fRec474[0];
			fRec475[1] = fRec475[0];
			fRec476[1] = fRec476[0];
			fRec477[1] = fRec477[0];
			fRec478[1] = fRec478[0];
			fRec479[1] = fRec479[0];
			fRec480[1] = fRec480[0];
			fRec481[1] = fRec481[0];
			fRec482[1] = fRec482[0];
			fRec483[1] = fRec483[0];
			fRec484[1] = fRec484[0];
			fRec485[1] = fRec485[0];
			fRec486[1] = fRec486[0];
			fRec487[1] = fRec487[0];
			fRec488[1] = fRec488[0];
			fRec489[1] = fRec489[0];
			fRec490[1] = fRec490[0];
			fRec491[1] = fRec491[0];
			fRec492[1] = fRec492[0];
			fRec493[1] = fRec493[0];
			fRec494[1] = fRec494[0];
			fRec495[1] = fRec495[0];
			fRec496[1] = fRec496[0];
			fRec497[1] = fRec497[0];
			fRec498[1] = fRec498[0];
			fRec499[1] = fRec499[0];
			fRec500[1] = fRec500[0];
			fRec501[1] = fRec501[0];
			fRec502[1] = fRec502[0];
			fRec503[1] = fRec503[0];
			fRec504[1] = fRec504[0];
			fRec505[1] = fRec505[0];
			fRec506[1] = fRec506[0];
			fRec507[1] = fRec507[0];
			fRec508[1] = fRec508[0];
			fRec509[1] = fRec509[0];
			fRec510[1] = fRec510[0];
			fRec511[1] = fRec511[0];
			fRec512[1] = fRec512[0];
			fRec513[1] = fRec513[0];
			fRec514[1] = fRec514[0];
			fRec515[1] = fRec515[0];
			fRec516[1] = fRec516[0];
			fRec517[1] = fRec517[0];
			fRec518[1] = fRec518[0];
			fRec519[1] = fRec519[0];
			fRec520[1] = fRec520[0];
			fRec521[1] = fRec521[0];
			fRec522[1] = fRec522[0];
			fRec523[1] = fRec523[0];
			fRec524[1] = fRec524[0];
			fRec525[1] = fRec525[0];
			fRec526[1] = fRec526[0];
			fRec527[1] = fRec527[0];
			fRec528[1] = fRec528[0];
			fRec529[1] = fRec529[0];
			fRec530[1] = fRec530[0];
			fRec531[1] = fRec531[0];
			fRec532[1] = fRec532[0];
			fRec533[1] = fRec533[0];
			fRec534[1] = fRec534[0];
			fRec535[1] = fRec535[0];
			fRec536[1] = fRec536[0];
			fRec537[1] = fRec537[0];
			fRec538[1] = fRec538[0];
			fRec539[1] = fRec539[0];
			fRec540[1] = fRec540[0];
			fRec541[1] = fRec541[0];
			fRec542[1] = fRec542[0];
			fRec543[1] = fRec543[0];
			fRec544[1] = fRec544[0];
			fRec545[1] = fRec545[0];
			fRec546[1] = fRec546[0];
			fRec547[1] = fRec547[0];
			fRec548[1] = fRec548[0];
			fRec549[1] = fRec549[0];
			fRec550[1] = fRec550[0];
			fRec551[1] = fRec551[0];
			fRec552[1] = fRec552[0];
			fRec553[1] = fRec553[0];
			fRec554[1] = fRec554[0];
			fRec555[1] = fRec555[0];
			fRec556[1] = fRec556[0];
			fRec557[1] = fRec557[0];
			fRec558[1] = fRec558[0];
			fRec559[1] = fRec559[0];
			fRec560[1] = fRec560[0];
			fRec561[1] = fRec561[0];
			fRec562[1] = fRec562[0];
			fRec563[1] = fRec563[0];
			fRec564[1] = fRec564[0];
			fRec565[1] = fRec565[0];
			fRec566[1] = fRec566[0];
			fRec567[1] = fRec567[0];
			fRec568[1] = fRec568[0];
			fRec569[1] = fRec569[0];
			fRec570[1] = fRec570[0];
			fRec571[1] = fRec571[0];
			fRec572[1] = fRec572[0];
			fRec573[1] = fRec573[0];
			fRec574[1] = fRec574[0];
			fRec575[1] = fRec575[0];
			fRec576[1] = fRec576[0];
			fRec577[1] = fRec577[0];
			fRec578[1] = fRec578[0];
			fRec579[1] = fRec579[0];
			fRec580[1] = fRec580[0];
			fRec581[1] = fRec581[0];
			fRec582[1] = fRec582[0];
			fRec583[1] = fRec583[0];
			fRec584[1] = fRec584[0];
			fRec585[1] = fRec585[0];
			fRec586[1] = fRec586[0];
			fRec587[1] = fRec587[0];
			fRec588[1] = fRec588[0];
			fRec589[1] = fRec589[0];
			fRec590[1] = fRec590[0];
			fRec591[1] = fRec591[0];
			fRec592[1] = fRec592[0];
			fRec593[1] = fRec593[0];
			fRec594[1] = fRec594[0];
			fRec595[1] = fRec595[0];
			fRec596[1] = fRec596[0];
			fRec597[1] = fRec597[0];
			fRec598[1] = fRec598[0];
			fRec599[1] = fRec599[0];
			fRec600[1] = fRec600[0];
			fRec601[1] = fRec601[0];
			fRec602[1] = fRec602[0];
			fRec603[1] = fRec603[0];
			fRec604[1] = fRec604[0];
			fRec605[1] = fRec605[0];
			fRec606[1] = fRec606[0];
			fRec607[1] = fRec607[0];
			fRec608[1] = fRec608[0];
			fRec609[1] = fRec609[0];
			fRec610[1] = fRec610[0];
			fRec611[1] = fRec611[0];
			fRec612[1] = fRec612[0];
			fRec613[1] = fRec613[0];
			fRec614[1] = fRec614[0];
			fRec615[1] = fRec615[0];
			fRec616[1] = fRec616[0];
			fRec617[1] = fRec617[0];
			fRec618[1] = fRec618[0];
			fRec619[1] = fRec619[0];
			fRec620[1] = fRec620[0];
			fRec621[1] = fRec621[0];
			fRec622[1] = fRec622[0];
			fRec623[1] = fRec623[0];
			fRec624[1] = fRec624[0];
			fRec625[1] = fRec625[0];
			fRec626[1] = fRec626[0];
			fRec627[1] = fRec627[0];
			fRec628[1] = fRec628[0];
			fRec629[1] = fRec629[0];
			fRec630[1] = fRec630[0];
			fRec631[1] = fRec631[0];
			fRec632[1] = fRec632[0];
			fRec633[1] = fRec633[0];
			fRec634[1] = fRec634[0];
			fRec635[1] = fRec635[0];
			fRec636[1] = fRec636[0];
			fRec637[1] = fRec637[0];
			fRec638[1] = fRec638[0];
			fRec639[1] = fRec639[0];
			fRec640[1] = fRec640[0];
			fRec641[1] = fRec641[0];
			fRec642[1] = fRec642[0];
			fRec643[1] = fRec643[0];
			fRec644[1] = fRec644[0];
			fRec645[1] = fRec645[0];
			fRec646[1] = fRec646[0];
			fRec647[1] = fRec647[0];
			fRec648[1] = fRec648[0];
			fRec649[1] = fRec649[0];
			fRec650[1] = fRec650[0];
			fRec651[1] = fRec651[0];
			fRec652[1] = fRec652[0];
			fRec653[1] = fRec653[0];
			fRec654[1] = fRec654[0];
			fRec655[1] = fRec655[0];
			fRec656[1] = fRec656[0];
			fRec657[1] = fRec657[0];
			fRec658[1] = fRec658[0];
			fRec659[1] = fRec659[0];
			fRec660[1] = fRec660[0];
			fRec661[1] = fRec661[0];
			fRec662[1] = fRec662[0];
			fRec663[1] = fRec663[0];
			fRec664[1] = fRec664[0];
			fRec665[1] = fRec665[0];
			fRec666[1] = fRec666[0];
			fRec667[1] = fRec667[0];
			fRec345[1] = fRec345[0];
			fRec346[1] = fRec346[0];
			fRec668[1] = fRec668[0];
			fRec669[1] = fRec669[0];
			fRec670[1] = fRec670[0];
			fRec343[1] = fRec343[0];
			fRec344[1] = fRec344[0];
			fRec671[1] = fRec671[0];
			fRec672[1] = fRec672[0];
			fRec342[1] = fRec342[0];
			fRec340[1] = fRec340[0];
			fRec341[1] = fRec341[0];
			fRec673[1] = fRec673[0];
			fRec674[1] = fRec674[0];
			fRec675[1] = fRec675[0];
			fRec676[1] = fRec676[0];
			fRec677[1] = fRec677[0];
			fVec1[1] = fVec1[0];
			fRec678[1] = fRec678[0];
			fRec339[1] = fRec339[0];
			fVec2[1] = fVec2[0];
			fRec679[1] = fRec679[0];
			IOTA0 = faust_wrap_add(IOTA0, 1);
			iRec681[1] = iRec681[0];
			fRec682[1] = fRec682[0];
			fRec683[1] = fRec683[0];
			fRec680[1] = fRec680[0];
		}
	}

};

#endif
