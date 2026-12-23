#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#include <mmdeviceapi.h>
#include <audioclient.h>
#include <functiondiscoverykeys_devpkey.h>
#include <ksmedia.h>
#include <jni.h>
#include <algorithm>
#include <cstdio>
#include <cstring>
#include <cmath>
#include <string>
#include <vector>

namespace {
struct Com {
    HRESULT status = CoInitializeEx(nullptr, COINIT_MULTITHREADED);
    ~Com() { if (SUCCEEDED(status)) CoUninitialize(); }
    bool usable() const { return SUCCEEDED(status) || status == RPC_E_CHANGED_MODE; }
};
template<class T> void release(T*& p) { if (p) { p->Release(); p = nullptr; } }
void error(JNIEnv* env, const char* phase, HRESULT hr) {
    char message[190]; std::snprintf(message,sizeof(message),"WASAPI %s (0x%08lx)",phase,static_cast<unsigned long>(hr));
    env->ThrowNew(env->FindClass("java/io/IOException"), message);
}
struct Output {
    Com com;
    IMMDeviceEnumerator* enumerator = nullptr;
    IMMDevice* device = nullptr;
    IAudioClient* client = nullptr;
    IAudioRenderClient* render = nullptr;
    UINT32 capacity = 0;
    int channels = 2;
    bool exclusive = false;
    bool started = false, paused = false;
    ~Output() {
        if (client && started) client->Stop();
        release(render); release(client); release(device); release(enumerator);
    }
};
Output* output(jlong id) { return reinterpret_cast<Output*>(static_cast<intptr_t>(id)); }
std::wstring text(JNIEnv* env,jstring s) {
    if (!s) return L"";
    const jchar* chars = env->GetStringChars(s,nullptr);
    if (!chars) return L"";
    std::wstring result(reinterpret_cast<const wchar_t*>(chars),env->GetStringLength(s));
    env->ReleaseStringChars(s,chars);
    return result;
}
jstring javaText(JNIEnv* env,const std::wstring& s) {
    return env->NewString(reinterpret_cast<const jchar*>(s.data()),static_cast<jsize>(s.size()));
}
HRESULT ensureStarted(Output* o) {
    if (o->started && !o->paused) return S_OK;
    HRESULT hr = o->client->Start();
    if (SUCCEEDED(hr)) { o->started = true; o->paused = false; }
    return hr;
}
}

extern "C" JNIEXPORT jobjectArray JNICALL Java_dev_noloquideus_nothingplayer_desktop_WindowsAudio_nativeDevices(JNIEnv* env,jobject) {
    Com com;
    IMMDeviceEnumerator* e=nullptr;
    HRESULT hr=com.usable()?CoCreateInstance(__uuidof(MMDeviceEnumerator),nullptr,CLSCTX_ALL,IID_PPV_ARGS(&e)):com.status;
    if (FAILED(hr)) { error(env,"enumerate",hr); return nullptr; }
    IMMDeviceCollection* collection=nullptr;
    hr=e->EnumAudioEndpoints(eRender,DEVICE_STATE_ACTIVE,&collection);
    if (FAILED(hr)) { release(e); error(env,"enumerate endpoints",hr); return nullptr; }
    UINT count=0; collection->GetCount(&count);
    std::vector<std::wstring> values;
    for(UINT i=0;i<count;i++) {
        IMMDevice* d=nullptr; if(FAILED(collection->Item(i,&d))) continue;
        LPWSTR id=nullptr;
        if(SUCCEEDED(d->GetId(&id))) {
            std::wstring label=L"Audio output";
            IPropertyStore* properties=nullptr;
            if(SUCCEEDED(d->OpenPropertyStore(STGM_READ,&properties))) {
                PROPVARIANT value; PropVariantInit(&value);
                if(SUCCEEDED(properties->GetValue(PKEY_Device_FriendlyName,&value)) && value.vt==VT_LPWSTR && value.pwszVal) label=value.pwszVal;
                PropVariantClear(&value); release(properties);
            }
            values.emplace_back(std::wstring(id)+L"\t"+label); CoTaskMemFree(id);
        }
        release(d);
    }
    release(collection); release(e);
    jobjectArray result=env->NewObjectArray(static_cast<jsize>(values.size()),env->FindClass("java/lang/String"),nullptr);
    for(jsize i=0;i<static_cast<jsize>(values.size());i++) { jstring value=javaText(env,values[i]); env->SetObjectArrayElement(result,i,value); env->DeleteLocalRef(value); }
    return result;
}

extern "C" JNIEXPORT jboolean JNICALL Java_dev_noloquideus_nothingplayer_desktop_WindowsAudio_nativeExclusiveSupported(JNIEnv* env,jobject,jstring endpoint,jint rate,jint channels) {
    if(rate<8000||rate>192000||(channels!=1&&channels!=2))return JNI_FALSE;
    Output o; if(!o.com.usable()) return JNI_FALSE;
    HRESULT hr=CoCreateInstance(__uuidof(MMDeviceEnumerator),nullptr,CLSCTX_ALL,IID_PPV_ARGS(&o.enumerator));
    if(FAILED(hr))return JNI_FALSE;
    auto id=text(env,endpoint);
    hr=id.empty()?o.enumerator->GetDefaultAudioEndpoint(eRender,eMultimedia,&o.device):o.enumerator->GetDevice(id.c_str(),&o.device);
    if(FAILED(hr))return JNI_FALSE;
    hr=o.device->Activate(__uuidof(IAudioClient),CLSCTX_ALL,nullptr,reinterpret_cast<void**>(&o.client));
    if(FAILED(hr))return JNI_FALSE;
    WAVEFORMATEXTENSIBLE fmt{};
    fmt.Format.wFormatTag=WAVE_FORMAT_EXTENSIBLE;fmt.Format.nChannels=static_cast<WORD>(channels);
    fmt.Format.nSamplesPerSec=rate;fmt.Format.wBitsPerSample=16;fmt.Format.nBlockAlign=static_cast<WORD>(channels*2);
    fmt.Format.nAvgBytesPerSec=rate*fmt.Format.nBlockAlign;fmt.Format.cbSize=22;fmt.Samples.wValidBitsPerSample=16;
    fmt.dwChannelMask=channels==1?SPEAKER_FRONT_CENTER:(SPEAKER_FRONT_LEFT|SPEAKER_FRONT_RIGHT);fmt.SubFormat=KSDATAFORMAT_SUBTYPE_PCM;
    return o.client->IsFormatSupported(AUDCLNT_SHAREMODE_EXCLUSIVE,&fmt.Format,nullptr)==S_OK?JNI_TRUE:JNI_FALSE;
}
extern "C" JNIEXPORT jlong JNICALL Java_dev_noloquideus_nothingplayer_desktop_WindowsAudio_nativeOpen(JNIEnv* env,jobject,jstring endpoint,jint rate,jint channels,jboolean exclusive) {
    if (rate<8000 || rate>192000 || (channels!=2 && !(exclusive && channels==1))) { error(env,"invalid format",E_INVALIDARG); return 0; }
    auto* o=new Output(); o->channels=channels; o->exclusive=exclusive;
    auto fail=[&](const char* phase,HRESULT hr)->jlong { delete o; error(env,phase,hr); return 0; };
    if (!o->com.usable()) return fail("COM",o->com.status);
    HRESULT hr=CoCreateInstance(__uuidof(MMDeviceEnumerator),nullptr,CLSCTX_ALL,IID_PPV_ARGS(&o->enumerator));
    if(FAILED(hr)) return fail("create enumerator",hr);
    auto id=text(env,endpoint);
    hr=id.empty()?o->enumerator->GetDefaultAudioEndpoint(eRender,eMultimedia,&o->device):o->enumerator->GetDevice(id.c_str(),&o->device);
    if(FAILED(hr)) return fail("open endpoint",hr);
    hr=o->device->Activate(__uuidof(IAudioClient),CLSCTX_ALL,nullptr,reinterpret_cast<void**>(&o->client));
    if(FAILED(hr)) return fail("activate",hr);
    WAVEFORMATEXTENSIBLE fmt{};
    fmt.Format.wFormatTag=WAVE_FORMAT_EXTENSIBLE; fmt.Format.nChannels=static_cast<WORD>(channels);
    fmt.Format.nSamplesPerSec=rate; fmt.Format.wBitsPerSample=exclusive?16:32; fmt.Format.nBlockAlign=static_cast<WORD>(channels*(exclusive?2:4));
    fmt.Format.nAvgBytesPerSec=rate*fmt.Format.nBlockAlign; fmt.Format.cbSize=22;
    fmt.Samples.wValidBitsPerSample=fmt.Format.wBitsPerSample; fmt.dwChannelMask=channels==1?SPEAKER_FRONT_CENTER:(SPEAKER_FRONT_LEFT|SPEAKER_FRONT_RIGHT);
    fmt.SubFormat=exclusive?KSDATAFORMAT_SUBTYPE_PCM:KSDATAFORMAT_SUBTYPE_IEEE_FLOAT;
    if(exclusive) {
        hr=o->client->IsFormatSupported(AUDCLNT_SHAREMODE_EXCLUSIVE,&fmt.Format,nullptr);
        if(hr!=S_OK) return fail("exclusive format unsupported",hr);
        hr=o->client->Initialize(AUDCLNT_SHAREMODE_EXCLUSIVE,0,1000000,0,&fmt.Format,nullptr);
        if(FAILED(hr)) return fail("initialize exclusive 16-bit PCM",hr);
    } else {
        hr=o->client->Initialize(AUDCLNT_SHAREMODE_SHARED,AUDCLNT_STREAMFLAGS_AUTOCONVERTPCM|AUDCLNT_STREAMFLAGS_SRC_DEFAULT_QUALITY,
            1000000,0,&fmt.Format,nullptr);
        if(FAILED(hr)) return fail("initialize shared float PCM",hr);
    }
    hr=o->client->GetBufferSize(&o->capacity);
    if(FAILED(hr)) return fail("buffer size",hr);
    hr=o->client->GetService(IID_PPV_ARGS(&o->render));
    if(FAILED(hr)) return fail("render service",hr);
    return reinterpret_cast<jlong>(o);
}
extern "C" JNIEXPORT jint JNICALL Java_dev_noloquideus_nothingplayer_desktop_WindowsAudio_nativeWrite(JNIEnv* env,jobject,jlong handle,jfloatArray samples,jint sampleCount) {
    auto* o=output(handle);
    if (!o || !samples || sampleCount<0 || sampleCount>env->GetArrayLength(samples) || sampleCount%o->channels) {error(env,"write arguments",E_INVALIDARG);return 0;}
    std::vector<float> pcm(sampleCount); env->GetFloatArrayRegion(samples,0,sampleCount,pcm.data());
    int frames=sampleCount/o->channels,written=0; auto deadline=GetTickCount64()+4000;
    while(written<frames) {
        UINT32 padding=0;
        HRESULT hr=o->client->GetCurrentPadding(&padding);
        if(FAILED(hr)) {error(env,"padding",hr);return written;}
        UINT32 room=o->capacity-padding;
        if (!room) {
            hr=ensureStarted(o); if(FAILED(hr)){error(env,"start",hr);return written;}
            if(GetTickCount64()>deadline){error(env,"buffer timeout",HRESULT_FROM_WIN32(ERROR_TIMEOUT));return written;}
            Sleep(2);continue;
        }
        UINT32 block=std::min(room,static_cast<UINT32>(frames-written));
        BYTE* buffer=nullptr; hr=o->render->GetBuffer(block,&buffer);
        if(FAILED(hr)){error(env,"get render buffer",hr);return written;}
        if(o->exclusive){
            auto* target=reinterpret_cast<short*>(buffer);
            for(UINT32 i=0;i<block*o->channels;i++)target[i]=static_cast<short>(std::clamp(std::lround((std::isfinite(pcm[written*o->channels+i])?pcm[written*o->channels+i]:0.0f)*32768.0f),-32768L,32767L));
        }else std::memcpy(buffer,pcm.data()+written*o->channels,block*o->channels*sizeof(float));
        hr=o->render->ReleaseBuffer(block,0);
        if(FAILED(hr)){error(env,"release render buffer",hr);return written;}
        written+=block;
        hr=ensureStarted(o);if(FAILED(hr)){error(env,"start",hr);return written;}
        deadline=GetTickCount64()+4000;
    }
    return written;
}
extern "C" JNIEXPORT jint JNICALL Java_dev_noloquideus_nothingplayer_desktop_WindowsAudio_nativePadding(JNIEnv* env,jobject,jlong handle) {
    auto* o=output(handle); if(!o)return 0; UINT32 pad=0; HRESULT hr=o->client->GetCurrentPadding(&pad);
    if(FAILED(hr)){error(env,"padding",hr);return 0;}return static_cast<jint>(pad);
}
extern "C" JNIEXPORT void JNICALL Java_dev_noloquideus_nothingplayer_desktop_WindowsAudio_nativePause(JNIEnv* env,jobject,jlong handle,jboolean paused) {
    auto* o=output(handle); if(!o || !o->started)return;
    if (static_cast<bool>(paused)==o->paused)return;
    HRESULT hr=paused?o->client->Stop():o->client->Start();
    if(FAILED(hr)){error(env,"pause/resume",hr);return;}o->paused=paused;
}
extern "C" JNIEXPORT void JNICALL Java_dev_noloquideus_nothingplayer_desktop_WindowsAudio_nativeClose(JNIEnv*,jobject,jlong handle) {delete output(handle);}

#include <wincrypt.h>
extern "C" JNIEXPORT jbyteArray JNICALL Java_dev_noloquideus_nothingplayer_desktop_WindowsSecrets_nativeProtect(JNIEnv* env,jobject,jbyteArray bytes,jboolean decrypt) {
    if(!bytes)return nullptr;
    auto length=env->GetArrayLength(bytes);
    if(length<=0||length>16*1024*1024){error(env,"credential data size",E_INVALIDARG);return nullptr;}
    std::vector<BYTE> buffer(length);
    env->GetByteArrayRegion(bytes,0,length,reinterpret_cast<jbyte*>(buffer.data()));
    DATA_BLOB input{static_cast<DWORD>(length),buffer.data()}, result{};
    BOOL ok=decrypt?CryptUnprotectData(&input,nullptr,nullptr,nullptr,nullptr,CRYPTPROTECT_UI_FORBIDDEN,&result):
        CryptProtectData(&input,L"Nothing Player accounts",nullptr,nullptr,nullptr,CRYPTPROTECT_UI_FORBIDDEN,&result);
    SecureZeroMemory(buffer.data(),buffer.size());
    if(!ok){error(env,"credential vault",HRESULT_FROM_WIN32(GetLastError()));return nullptr;}
    jbyteArray output=env->NewByteArray(result.cbData);
    if(output)env->SetByteArrayRegion(output,0,result.cbData,reinterpret_cast<jbyte*>(result.pbData));
    SecureZeroMemory(result.pbData,result.cbData);LocalFree(result.pbData);
    return output;
}
