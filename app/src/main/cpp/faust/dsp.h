#pragma once

struct Meta {
    virtual ~Meta() = default;
    virtual void declare(const char*, const char*) {}
};

struct UI {
    virtual ~UI() = default;
    virtual void openVerticalBox(const char*) {}
    virtual void closeBox() {}
    virtual void addCheckButton(const char*, float*) {}
    virtual void addHorizontalSlider(const char*, float*, float, float, float, float) {}
    virtual void addNumEntry(const char*, float*, float, float, float, float) {}
};

struct dsp {
    virtual ~dsp() = default;
    virtual int getNumInputs() = 0;
    virtual int getNumOutputs() = 0;
    virtual void init(int) = 0;
    virtual void buildUserInterface(UI*) = 0;
    virtual void compute(int, float**, float**) = 0;
};
