const fs = require('node:fs');
const path = require('node:path');
const { withAndroidManifest, withAppBuildGradle, withDangerousMod, withMainApplication } =
  require('expo/config-plugins');

const imeService = '.BurmeseKeyboardService';

function addAfter(source, needle, addition) {
  if (source.includes(addition.trim())) return source;
  if (!source.includes(needle)) throw new Error(`MyanKey could not find ${needle} in Expo's Android template.`);
  return source.replace(needle, (match) => match + addition);
}

module.exports = function withMyanKey(config) {
  config = withAndroidManifest(config, (mod) => {
    const app = mod.modResults.manifest.application[0];
    app.activity ??= [];
    app.service ??= [];
    for (const [name, theme] of [
      ['.NativeSettingsActivity', '@style/Theme.Material3.DayNight.NoActionBar'],
      ['.VoiceInputActivity', '@style/Theme.Material3.DayNight.Dialog'],
    ]) {
      if (!app.activity.some((item) => item.$['android:name'] === name)) {
        app.activity.push({ $: { 'android:name': name, 'android:exported': 'false', 'android:theme': theme } });
      }
    }
    if (!app.service.some((item) => item.$['android:name'] === imeService)) {
      app.service.push({
        $: {
          'android:name': imeService,
          'android:exported': 'true',
          'android:label': '@string/ime_name',
          'android:permission': 'android.permission.BIND_INPUT_METHOD',
        },
        'intent-filter': [{ action: [{ $: { 'android:name': 'android.view.InputMethod' } }] }],
        'meta-data': [{ $: { 'android:name': 'android.view.im', 'android:resource': '@xml/method' } }],
      });
    }
    return mod;
  });

  config = withAppBuildGradle(config, (mod) => {
    mod.modResults.contents = addAfter(mod.modResults.contents,
      'apply plugin: "org.jetbrains.kotlin.android"',
      '\napply plugin: "kotlin-kapt"');
    mod.modResults.contents = addAfter(mod.modResults.contents, 'dependencies {', `
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    kapt("androidx.room:room-compiler:2.7.2")
`);
    return mod;
  });

  config = withMainApplication(config, (mod) => {
    mod.modResults.contents = addAfter(
      mod.modResults.contents,
      'PackageList(this).packages.apply {',
      '\n              add(MyanKeyPackage())',
    );
    return mod;
  });

  return withDangerousMod(config, ['android', (mod) => {
    const mobile = mod.modRequest.projectRoot;
    const native = path.resolve(mobile, '../app/src/main');
    const main = path.join(mod.modRequest.platformProjectRoot, 'app/src/main');
    const java = path.join(main, 'java/com/myankey/ime');
    const source = path.join(native, 'java/com/myankey/ime');
    fs.mkdirSync(java, { recursive: true });
    for (const name of fs.readdirSync(source)) {
      if (name === 'MainActivity.kt') {
        const legacy = fs.readFileSync(path.join(source, name), 'utf8');
        fs.writeFileSync(path.join(java, 'NativeSettingsActivity.kt'), legacy.replaceAll('MainActivity', 'NativeSettingsActivity'));
      } else {
        fs.copyFileSync(path.join(source, name), path.join(java, name));
      }
    }
    fs.copyFileSync(path.join(mobile, 'native/MyanKeyPackage.kt'), path.join(java, 'MyanKeyPackage.kt'));

    const resources = path.join(native, 'res');
    const destination = path.join(main, 'res');
    const expoValues = ['colors.xml', 'styles.xml', 'strings.xml'].map((name) => path.join('values', name));
    fs.cpSync(resources, destination, {
      recursive: true,
      filter: (file) => !expoValues.includes(path.relative(resources, file)),
    });
    // Expo's default WebP icons have the same Android resource names as MyanKey's PNGs.
    for (const density of ['mdpi', 'hdpi', 'xhdpi', 'xxhdpi', 'xxxhdpi']) {
      for (const icon of ['ic_launcher', 'ic_launcher_round']) {
        fs.rmSync(path.join(destination, `mipmap-${density}`, `${icon}.webp`), { force: true });
      }
    }
    fs.copyFileSync(path.join(resources, 'values/styles.xml'), path.join(destination, 'values/myankey_styles.xml'));
    const strings = fs.readFileSync(path.join(resources, 'values/strings.xml'), 'utf8');
    fs.writeFileSync(path.join(destination, 'values/myankey_strings.xml'),
      strings.replace(/^\s*<string name="app_name">.*<\/string>\n/m, '\n'));
    return mod;
  }]);
};
