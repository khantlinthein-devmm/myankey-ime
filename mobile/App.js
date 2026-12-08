import React, { useEffect, useState } from 'react';
import {
  AppState, NativeModules, Pressable, ScrollView, StyleSheet, Switch, Text, TextInput, View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

const keyboard = NativeModules.MyanKey;
const toggles = [
  ['pref_swipe_typing', 'Swipe typing'],
  ['pref_haptic', 'Key vibration'],
  ['pref_sound', 'Key sounds'],
  ['pref_number_row', 'Number row'],
];

function Action({ label, onPress, primary = false }) {
  return (
    <Pressable accessibilityRole="button" onPress={onPress}
      style={({ pressed }) => [styles.action, primary && styles.primary, pressed && styles.pressed]}>
      <Text style={[styles.actionText, primary && styles.primaryText]}>{label}</Text>
    </Pressable>
  );
}

export default function App() {
  const [settings, setSettings] = useState(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (!keyboard) return;
    let active = true;
    const refresh = async () => {
      try {
        const values = await keyboard.readSettings();
        if (active) {
          setSettings(values);
          setFailed(false);
        }
      } catch {
        if (active) setFailed(true);
      }
    };
    refresh();
    const subscription = AppState.addEventListener('change', (state) => {
      if (state === 'active') refresh();
    });
    return () => {
      active = false;
      subscription.remove();
    };
  }, []);

  return (
    <SafeAreaView style={styles.page}>
      <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
        <Text accessibilityRole="header" style={styles.title}>MyanKey</Text>
        <View style={styles.card}>
          <Text accessibilityRole="header" style={styles.heading}>Keyboard setup</Text>
          {!keyboard ? (
            <Text style={styles.detail}>Install the MyanKey Android build to enable the system keyboard.</Text>
          ) : (
            <>
              <Text style={styles.detail} accessibilityLiveRegion="polite">
                {failed ? 'Could not read keyboard settings.'
                  : settings?.enabled ? 'MyanKey is enabled.'
                    : settings ? 'Enable MyanKey in Android settings.' : 'Checking keyboard status…'}
              </Text>
              <Action label="Open Android keyboard settings" primary
                onPress={() => keyboard.openKeyboardSettings()} />
              <Action label="Choose active keyboard" onPress={() => keyboard.showKeyboardPicker()} />
            </>
          )}
        </View>
        <View style={styles.card}>
          <Text accessibilityRole="header" style={styles.heading}>Try typing</Text>
          <Text style={styles.detail}>Tap the globe on MyanKey to pick English, မြန်မာ, or Myanglish.</Text>
          <TextInput
            accessibilityLabel="Try typing"
            autoCapitalize="none"
            multiline
            placeholder="Try mingalaba in Myanglish"
            placeholderTextColor="#66728b"
            style={styles.input}
          />
        </View>
        {settings && (
          <View style={styles.card}>
            <Text accessibilityRole="header" style={styles.heading}>Preferences</Text>
            {toggles.map(([key, label]) => (
              <View key={key} style={styles.setting}>
                <Text style={styles.settingLabel}>{label}</Text>
                <Switch accessibilityLabel={label} value={settings[key]}
                  onValueChange={(value) => {
                    keyboard.setToggle(key, value);
                    setSettings((current) => ({ ...current, [key]: value }));
                  }} />
              </View>
            ))}
            <Action label="Advanced keyboard settings" onPress={() => keyboard.openAdvancedSettings()} />
          </View>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  page: { flex: 1, backgroundColor: '#edf2fa' },
  content: { padding: 20, gap: 16, width: '100%', maxWidth: 560, alignSelf: 'center' },
  title: { color: '#142540', fontSize: 36, fontWeight: '800', letterSpacing: -1.5 },
  card: { backgroundColor: '#fff', borderRadius: 20, padding: 18, gap: 10 },
  heading: { color: '#142540', fontSize: 21, fontWeight: '700' },
  detail: { color: '#495974', fontSize: 15, lineHeight: 22 },
  action: { minHeight: 46, justifyContent: 'center', paddingHorizontal: 14, borderRadius: 12, backgroundColor: '#eaf1ff' },
  primary: { backgroundColor: '#1850ae' },
  pressed: { opacity: 0.75 },
  actionText: { color: '#153c7b', fontSize: 15, fontWeight: '700' },
  primaryText: { color: '#fff' },
  input: { backgroundColor: '#f4f7fc', borderColor: '#c0cce0', borderWidth: 1, borderRadius: 12,
    minHeight: 96, fontSize: 17, padding: 12, textAlignVertical: 'top', color: '#142540' },
  setting: { minHeight: 46, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 10 },
  settingLabel: { color: '#142540', fontSize: 16 },
});
