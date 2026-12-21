use jni::objects::{JClass, JFloatArray};
use jni::sys::{jboolean, jfloat, jint, jlong};
use jni::JNIEnv;
use sotf_host::plugin::ProcessContext;
use sotf_host::parametric_plugin::ParametricPlugin;
use sotf_host::ParametricInPlacePlugin;
use sotf_plugin_gain::GainPlugin;
use sotf_plugin_limiter::LimiterPlugin;
use sotf_plugin_stereo_imager::{StereoImagerPlugin, StereoImagerPluginParams};
use sotf_plugin_eq::EqPlugin;
use sotf_plugin_analog_compressor::AnalogCompressorPlugin;
use sotf_plugin_loudness_compensation::LoudnessCompensationPlugin;
use sotf_plugin_dynamic_eq::{DynamicEqPlugin, DynamicEqPluginParams, DynEqBandParams};
use sotf_plugin_dynamic_eq::params::DynEqShape;
use math_audio_iir_fir::{Biquad, BiquadFilterType};

const SOTF_EQ_STAGE_FILTERS: usize = 20;


fn create_eq_stage(channels: usize, rate: f64) -> Option<EqPlugin> {
    let mut eq = EqPlugin::new(channels, Vec::new());
    if eq.plugin_initialize(rate).is_err() { return None; }
    Some(eq)
}


struct Engine {
    gain: GainPlugin,
    eq_stages: Vec<EqPlugin>,
    compressor: AnalogCompressorPlugin,
    loudness: LoudnessCompensationPlugin,
    dynamic_eq: DynamicEqPlugin,
    dynamic_bass_enabled: bool,
    compressor_enabled: bool,
    loudness_enabled: bool,
    limiter: LimiterPlugin,
    imager: Option<StereoImagerPlugin>,
    limiter_enabled: bool,
    width: f32,
    channels: usize,
    rate: f64,
    input: Vec<f32>,
    output: Vec<f32>,
    eq_output: Vec<f32>,
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_noloquideus_nothingplayer_equalizer_SotfRustNative_nativeCreate(
    _env: JNIEnv, _class: JClass, rate: jint, channels: jint,
) -> jlong {
    if rate < 8000 || !(1..=2).contains(&channels) { return 0; }
    let mut gain = GainPlugin::new(channels as usize, 0.0);
    if gain.plugin_initialize(rate as f64).is_err() { return 0; }
    let mut limiter = LimiterPlugin::new(channels as usize, -0.1, 50.0, 0.0, false);
    if limiter.initialize(rate as f64).is_err() { return 0; }
    let Some(eq) = create_eq_stage(channels as usize, rate as f64) else { return 0; };
    let mut compressor = AnalogCompressorPlugin::new(channels as usize);
    if compressor.initialize(rate as f64).is_err() { return 0; }
    let mut loudness = LoudnessCompensationPlugin::new(channels as usize, 120.0, 3.0, 4_000.0, 2.0);
    if loudness.initialize(rate as f64).is_err() { return 0; }
    let bass_band = DynEqBandParams { shape: DynEqShape::LowShelf, frequency: 120.0,
        q: 0.707, gain: 3.0, band_threshold: -26.0, band_ratio: 1.5, ..Default::default() };
    let bass_params = DynamicEqPluginParams { num_bands: 1, threshold: -26.0, ratio: 1.5,
        bands: vec![bass_band], ..Default::default() };
    let Ok(dynamic_eq) = DynamicEqPlugin::try_from_params_at_sample_rate(channels as usize, bass_params, rate as f64)
        else { return 0; };
    let imager = if channels == 2 {
        let mut plugin = StereoImagerPlugin::new(2, StereoImagerPluginParams::default());
        if plugin.initialize(rate as f64).is_err() { return 0; }
        Some(plugin)
    } else { None };
    Box::into_raw(Box::new(Engine { gain, eq_stages: vec![eq], compressor, loudness, dynamic_eq, dynamic_bass_enabled: false,
        compressor_enabled: false, loudness_enabled: false,
        limiter, imager, limiter_enabled: false, width: 1.0,
        channels: channels as usize, rate: rate as f64, input: Vec::new(), output: Vec::new(), eq_output: Vec::new() })) as jlong
}

#[unsafe(no_mangle)]
pub unsafe extern "system" fn Java_dev_noloquideus_nothingplayer_equalizer_SotfRustNative_nativeSetGain(
    _env: JNIEnv, _class: JClass, handle: jlong, db: jfloat,
) -> jboolean {
    if handle == 0 || !db.is_finite() { return 0; }
    let engine = unsafe { &mut *(handle as *mut Engine) };
    engine.gain.set_gain_db(db);
    1
}

#[unsafe(no_mangle)]
pub unsafe extern "system" fn Java_dev_noloquideus_nothingplayer_equalizer_SotfRustNative_nativeSetOptions(
    _env: JNIEnv, _class: JClass, handle: jlong, limiter: jboolean, width: jfloat,
    loudness: jboolean, compressor: jboolean, threshold: jfloat, ratio: jfloat, dynamic_bass: jboolean,
) -> jboolean {
    if handle == 0 || !width.is_finite() || !threshold.is_finite() || !ratio.is_finite() { return 0; }
    let engine = unsafe { &mut *(handle as *mut Engine) };
    engine.limiter_enabled = limiter != 0;
    engine.loudness_enabled = loudness != 0;
    engine.compressor_enabled = compressor != 0;
    engine.dynamic_bass_enabled = dynamic_bass != 0;
    engine.width = width.clamp(0.0, 2.0);
    use sotf_host::parameters::{ParameterId, ParameterValue};
    let mut compressor_values = sotf_host::parametric_plugin::ParameterSet::new();
    compressor_values.insert(ParameterId::from("threshold"), ParameterValue::Float(threshold.clamp(-60.0, 0.0)));
    compressor_values.insert(ParameterId::from("ratio"), ParameterValue::Float(ratio.clamp(1.0, 20.0)));
    if engine.compressor.apply_values(compressor_values).is_err() { return 0; }
    if let Some(imager) = &mut engine.imager {
        let mut values = sotf_host::parametric_plugin::ParameterSet::new();
        values.insert(ParameterId::from("width"), ParameterValue::Float(engine.width));
        if imager.apply_values(values).is_err() { return 0; }
    }
    1
}

/// Each band is [Hz, gain dB, Q, type index, enabled].
#[unsafe(no_mangle)]
pub unsafe extern "system" fn Java_dev_noloquideus_nothingplayer_equalizer_SotfRustNative_nativeSetEq(
    env: JNIEnv, _class: JClass, handle: jlong, bands: JFloatArray, bass_db: jfloat, clarity: jboolean,
) -> jboolean {
    if handle == 0 { return 0; }
    let engine = unsafe { &mut *(handle as *mut Engine) };
    let Ok(count) = env.get_array_length(&bands) else { return 0; };
    // Five values describe one band. Keep the native limit aligned with the
    // Android settings model (up to 64 filters), rather than silently
    // rejecting a valid 21+ band device correction plus global EQ chain.
    if count < 0 || count % 5 != 0 || count > 320 { return 0; }
    let mut values = vec![0f32; count as usize];
    if env.get_float_array_region(&bands, 0, &mut values).is_err() { return 0; }
    let mut filters = Vec::new();
    for band in values.chunks_exact(5) {
        if band[4] < 0.5 { continue; }
        let kind = match band[3] as i32 {
            1 => BiquadFilterType::Lowshelf,
            2 => BiquadFilterType::Highshelf,
            3 => BiquadFilterType::Lowpass,
            4 => BiquadFilterType::Highpass,
            5 => BiquadFilterType::Notch,
            _ => BiquadFilterType::Peak,
        };
        if band.iter().any(|v| !v.is_finite()) { return 0; }
        let max_hz = (engine.rate as f32 * 0.45).min(20_000.0);
        filters.push(Biquad::new(kind, band[0].clamp(20.0, max_hz) as f64,
            engine.rate, band[2].clamp(0.1, 10.0) as f64, band[1].clamp(-12.0, 12.0) as f64));
    }
    if bass_db.is_finite() && bass_db.abs() > 0.01 {
        filters.push(Biquad::new(BiquadFilterType::Lowshelf, 120.0, engine.rate, 0.707,
            bass_db.clamp(-12.0, 12.0) as f64));
    }
    if clarity != 0 {
        filters.push(Biquad::new(BiquadFilterType::Highshelf, 4_000.0, engine.rate, 0.707, 2.5));
    }
    let stage_count = filters.len().div_ceil(SOTF_EQ_STAGE_FILTERS).max(1);
    while engine.eq_stages.len() < stage_count {
        let Some(stage) = create_eq_stage(engine.channels, engine.rate) else { return 0; };
        engine.eq_stages.push(stage);
    }
    engine.eq_stages.truncate(stage_count);
    if filters.is_empty() {
        return if engine.eq_stages[0].set_filters(Vec::new()).is_ok() { 1 } else { 0 };
    }
    for (index, chunk) in filters.chunks(SOTF_EQ_STAGE_FILTERS).enumerate() {
        if engine.eq_stages[index].set_filters(chunk.to_vec()).is_err() { return 0; }
    }
    1
}

#[unsafe(no_mangle)]
pub unsafe extern "system" fn Java_dev_noloquideus_nothingplayer_equalizer_SotfRustNative_nativeProcess(
    env: JNIEnv, _class: JClass, handle: jlong, input: JFloatArray,
) -> jni::sys::jfloatArray {
    if handle == 0 { return std::ptr::null_mut(); }
    let engine = unsafe { &mut *(handle as *mut Engine) };
    let Ok(length) = env.get_array_length(&input) else { return std::ptr::null_mut(); };
    let len = length as usize;
    if len == 0 || len % engine.channels != 0 { return std::ptr::null_mut(); }
    engine.input.resize(len, 0.0);
    engine.output.resize(len, 0.0);
    engine.eq_output.resize(len, 0.0);
    if env.get_float_array_region(&input, 0, &mut engine.input).is_err() { return std::ptr::null_mut(); }
    // Keep callbacks within upstream plugins' prepared block sizes. State
    // persists across chunks; only the outer JNI array spans the whole block.
    for start in (0..len).step_by(engine.channels * 2048) {
        let end = (start + engine.channels * 2048).min(len);
        let ctx = ProcessContext::new(engine.rate, (end - start) / engine.channels);
        let input_chunk = &engine.input[start..end];
        let output_chunk = &mut engine.output[start..end];
        let eq_chunk = &mut engine.eq_output[start..end];
        if engine.gain.process(input_chunk, output_chunk, &ctx).is_err() { return std::ptr::null_mut(); }
        for stage in &mut engine.eq_stages {
            if stage.process(output_chunk, eq_chunk, &ctx).is_err() { return std::ptr::null_mut(); }
            output_chunk.copy_from_slice(eq_chunk);
        }
        if engine.dynamic_bass_enabled && engine.dynamic_eq.process_in_place(output_chunk, &ctx).is_err() { return std::ptr::null_mut(); }
        if engine.loudness_enabled && engine.loudness.process_in_place(output_chunk, &ctx).is_err() { return std::ptr::null_mut(); }
        if engine.compressor_enabled && engine.compressor.process_in_place(output_chunk, &ctx).is_err() { return std::ptr::null_mut(); }
        if engine.width != 1.0 {
            if let Some(imager) = &mut engine.imager {
                if imager.process_in_place(output_chunk, &ctx).is_err() { return std::ptr::null_mut(); }
            }
        }
        if engine.limiter_enabled && engine.limiter.process_in_place(output_chunk, &ctx).is_err() { return std::ptr::null_mut(); }
    }
    let Ok(result) = env.new_float_array(length) else { return std::ptr::null_mut(); };
    if env.set_float_array_region(&result, 0, &engine.output).is_err() { return std::ptr::null_mut(); }
    result.into_raw()
}

#[unsafe(no_mangle)]
pub unsafe extern "system" fn Java_dev_noloquideus_nothingplayer_equalizer_SotfRustNative_nativeProcessInto(
    env: JNIEnv, _class: JClass, handle: jlong, input: JFloatArray, output: JFloatArray,
) -> jni::sys::jint {
    if handle == 0 { return -1; }
    let engine = unsafe { &mut *(handle as *mut Engine) };
    let Ok(length) = env.get_array_length(&input) else { return -1; };
    let Ok(out_length) = env.get_array_length(&output) else { return -1; };
    let len = length as usize;
    if len == 0 || len % engine.channels != 0 || (out_length as usize) < len { return -1; }
    engine.input.resize(len, 0.0);
    engine.output.resize(len, 0.0);
    engine.eq_output.resize(len, 0.0);
    if env.get_float_array_region(&input, 0, &mut engine.input).is_err() { return -1; }
    for start in (0..len).step_by(engine.channels * 2048) {
        let end = (start + engine.channels * 2048).min(len);
        let ctx = ProcessContext::new(engine.rate, (end - start) / engine.channels);
        let input_chunk = &engine.input[start..end];
        let output_chunk = &mut engine.output[start..end];
        let eq_chunk = &mut engine.eq_output[start..end];
        if engine.gain.process(input_chunk, output_chunk, &ctx).is_err() { return -1; }
        for stage in &mut engine.eq_stages {
            if stage.process(output_chunk, eq_chunk, &ctx).is_err() { return -1; }
            output_chunk.copy_from_slice(eq_chunk);
        }
        if engine.dynamic_bass_enabled && engine.dynamic_eq.process_in_place(output_chunk, &ctx).is_err() { return -1; }
        if engine.loudness_enabled && engine.loudness.process_in_place(output_chunk, &ctx).is_err() { return -1; }
        if engine.compressor_enabled && engine.compressor.process_in_place(output_chunk, &ctx).is_err() { return -1; }
        if engine.width != 1.0 {
            if let Some(imager) = &mut engine.imager {
                if imager.process_in_place(output_chunk, &ctx).is_err() { return -1; }
            }
        }
        if engine.limiter_enabled && engine.limiter.process_in_place(output_chunk, &ctx).is_err() { return -1; }
    }
    if env.set_float_array_region(&output, 0, &engine.output).is_err() { return -1; }
    length
}

#[unsafe(no_mangle)]
pub unsafe extern "system" fn Java_dev_noloquideus_nothingplayer_equalizer_SotfRustNative_nativeRelease(
    _env: JNIEnv, _class: JClass, handle: jlong,
) {
    if handle != 0 { drop(unsafe { Box::from_raw(handle as *mut Engine) }); }
}

#[unsafe(no_mangle)]
pub unsafe extern "system" fn Java_dev_noloquideus_nothingplayer_equalizer_SotfRustNative_nativeReset(
    _env: JNIEnv, _class: JClass, handle: jlong,
) {
    if handle == 0 { return; }
    let engine = unsafe { &mut *(handle as *mut Engine) };
    engine.gain.plugin_reset();
    engine.eq_stages.iter_mut().for_each(|stage| stage.plugin_reset());
    engine.compressor.reset();
    engine.loudness.reset();
    engine.dynamic_eq.reset();
    engine.limiter.reset();
    if let Some(imager) = &mut engine.imager { imager.reset(); }
}

/// Fit ten real PEQ filters to an imported frequency-response measurement
/// using the pinned upstream AutoEQ optimizer. Runs off the UI thread.
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_noloquideus_nothingplayer_equalizer_AutoEqRustNative_nativeOptimize(
    env: JNIEnv, _class: JClass, frequencies: JFloatArray, measured_db: JFloatArray,
    filter_count: jint, max_boost_db: jfloat, sample_rate: jint, target: jint, max_evaluations: jint,
) -> jni::sys::jfloatArray {
    use autoeq_optim::{OptimParams, OptimizationConfig, PeqModel, ObjectiveDataBuilder};
    use autoeq_optim::optim::{optimize_filters, setup::{initial_guess, setup_bounds}};
    let Ok(count) = env.get_array_length(&frequencies) else { return std::ptr::null_mut(); };
    if count < 10 || count > 8192 || env.get_array_length(&measured_db).ok() != Some(count) {
        return std::ptr::null_mut();
    }
    let mut hz = vec![0f32; count as usize];
    let mut db = vec![0f32; count as usize];
    if env.get_float_array_region(&frequencies, 0, &mut hz).is_err()
        || env.get_float_array_region(&measured_db, 0, &mut db).is_err() {
        return std::ptr::null_mut();
    }
    if hz.iter().zip(&db).enumerate().any(|(i, (f, d))| !f.is_finite() || !d.is_finite()
        || *f < 20.0 || *f > 20_000.0 || i > 0 && *f <= hz[i - 1]) {
        return std::ptr::null_mut();
    }
    let filter_count = (filter_count as usize).clamp(1, 16);
    let max_boost_db = (max_boost_db as f64).clamp(1.0, 12.0);
    let sample_rate = (sample_rate as f64).clamp(8_000.0, 192_000.0);
    let loss = match target {
        0 => autoeq_optim::LossType::HeadphoneFlat,
        2 => autoeq_optim::LossType::SpeakerFlatAsymmetric,
        _ => autoeq_optim::LossType::SpeakerFlat,
    };
    let mut config = OptimizationConfig::default();
    config.num_filters = filter_count;
    config.peq_model = PeqModel::Pk;
    config.loss = loss;
    config.sample_rate = sample_rate;
    config.maxeval = (max_evaluations as usize).clamp(100, 10_000);
    config.no_parallel = true;
    let params = OptimParams::from(&config);
    let freqs = ndarray::Array1::from_vec(hz.iter().map(|v| *v as f64).collect());
    let measured = ndarray::Array1::from_vec(db.iter().map(|v| *v as f64).collect());
    let objective = match ObjectiveDataBuilder::new(
        freqs, ndarray::Array1::zeros(count as usize), measured, sample_rate,
        PeqModel::Pk, loss,
    ).min_spacing_oct(0.1).max_db(max_boost_db).min_db(-12.0).freq_range(20.0, 20_000.0)
        .smoothing(false, 3).build() {
        Ok(v) => v,
        Err(_) => return std::ptr::null_mut(),
    };
    let (lower, upper) = setup_bounds(&params);
    let mut x = initial_guess(&params, &lower, &upper);
    if optimize_filters(&mut x, &lower, &upper, objective, &params).is_err() {
        return std::ptr::null_mut();
    }
    let mut bands = (0..filter_count).map(|i| {
        let p = autoeq_optim::core::param_utils::get_filter_params(&x, i, PeqModel::Pk);
        [10f64.powf(p.freq) as f32, p.gain as f32, p.q as f32]
    }).collect::<Vec<_>>();
    bands.sort_by(|a, b| a[0].total_cmp(&b[0]));
    let flattened = bands.into_iter().flatten().collect::<Vec<_>>();
    let Ok(result) = env.new_float_array(flattened.len() as i32) else { return std::ptr::null_mut(); };
    if env.set_float_array_region(&result, 0, &flattened).is_err() { return std::ptr::null_mut(); }
    result.into_raw()
}
