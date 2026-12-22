// One-phone LIVE overlay entry point (Android 14 / Motorola G24).
// No camera, tutorial carousel, second-phone steps or broker automation.
// Native MediaProjection permission is requested at every Android session.
import React, { useEffect, useRef, useState } from 'react';
import {
  ActivityIndicator,
  NativeModules,
  Platform,
  Pressable,
  SafeAreaView,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { StatusBar } from 'expo-status-bar';

type Session = 'OFF' | 'STARTING' | 'ON';

export default function App() {
  const [session, setSession] = useState<Session>('OFF');
  const [touchAccessStatus, setTouchAccessStatus] = useState('VERIFICARE…');
  const [status, setStatus] = useState('Pregătit pentru analiza graficului.');
  const busy = useRef(false);
  const [details, setDetails] = useState(false);
  const [installedBuild, setInstalledBuild] = useState('Se verifică versiunea instalată…');
  const [liveDiagnostics, setLiveDiagnostics] = useState('FLUX OPRIT · pornește LIVE pentru diagnostic');

  useEffect(() => {
    let alive = true;
    if (Platform.OS !== 'android' || !NativeModules.ScalpOverlay?.getBuildInfo) {
      setInstalledBuild('Compilare Android neidentificată');
      return () => { alive = false; };
    }
    NativeModules.ScalpOverlay.getBuildInfo()
      .then((value: unknown) => {
        if (alive) setInstalledBuild(String(value));
      })
      .catch(() => {
        if (alive) setInstalledBuild('Compilare Android neidentificată');
      });
    return () => { alive = false; };
  }, []);

  useEffect(() => {
    let alive = true;
    const native = Platform.OS === 'android' ? NativeModules.ScalpOverlay : null;
    if (!native?.getLiveDiagnostics) return () => { alive = false; };
    let requesting = false;
    const refresh = () => {
      if (requesting) return;
      requesting = true;
      native.getLiveDiagnostics()
        .then((value: unknown) => { if (alive) setLiveDiagnostics(String(value)); })
        .catch(() => { if (alive) setLiveDiagnostics('Diagnostic LIVE indisponibil'); })
        .finally(() => { requesting = false; });
    };
    refresh();
    const refreshTouch = () => {
      if (!native?.getTouchTestStatus) return;
      native.getTouchTestStatus().then((value: unknown) => {
        if (alive) setTouchAccessStatus(String(value));
      }).catch(() => { if (alive) setTouchAccessStatus('NECUNOSCUT'); });
    };
    refreshTouch();
    const interval = setInterval(() => { refresh(); refreshTouch(); }, 2500);
    return () => { alive = false; clearInterval(interval); };
  }, []);

  async function toggleOverlay() {
    if (busy.current) return;
    busy.current = true;
    try {
      if (Platform.OS !== 'android' || !NativeModules.ScalpOverlay) {
        setStatus('Suprapunerea necesită aplicația Android instalată.');
        return;
      }
      if (session === 'ON') {
        await NativeModules.ScalpOverlay.stopOverlayMode();
        setSession('OFF');
        setStatus('Suprapunerea este oprită.');
        return;
      }
      setSession('STARTING');
      setStatus('Verific conexiunea Android…');
      const response = await NativeModules.ScalpOverlay.startOverlayMode();
      if (response === 'STARTED') {
        setSession('ON');
        setStatus('Suprapunere pornită. Deschide graficul pentru analiză.');
      } else if (response === 'ACCESS_NOT_CONNECTED') {
        setSession('OFF');
        setStatus('Android nu a conectat accesibilitatea. Poți reîncerca LIVE sau verifica setarea.');
      } else if (response === 'OVERLAY_PERMISSION_REQUIRED') {
        setSession('OFF');
        setStatus('Permite „Afișare peste alte aplicații”, apoi apasă din nou LIVE.');
      } else {
        setSession('OFF');
        setStatus('Nu am putut confirma captura: ' + String(response ?? 'necunoscut'));
      }
    } catch (error) {
      setSession('OFF');
      const text = error instanceof Error ? error.message : String(error);
      setStatus('Captura nu a pornit: ' + text);
    } finally {
      busy.current = false;
    }
  }

  async function openTouchTest() {
    try {
      await NativeModules.ScalpOverlay.openTouchTest();
    } catch {
      setStatus('Testul de atingere nu a putut fi deschis.');
    }
  }

  async function openAccessibility() {
    try { await NativeModules.ScalpOverlay.openAccessibilitySettings(); }
    catch { setStatus('Nu pot deschide setările Android.'); }
  }

  async function openAppSettings() {
    try { await NativeModules.ScalpOverlay.openAppSettings(); }
    catch { setStatus('Nu pot deschide informațiile aplicației.'); }
  }

  const active = session === 'ON';
  return (
    <SafeAreaView style={styles.root}>
      <StatusBar style="light" />
      <ScrollView contentContainerStyle={styles.page}>
        <View style={styles.header}>
          <View style={styles.titleRow}>
            <Text style={[styles.brand, styles.brandCyan]}>SC</Text>
            <Text style={[styles.brand, styles.brandViolet]}>ALP </Text>
            <Text style={[styles.brand, styles.brandPink]}>ATLAS</Text>
          </View>
          <Text style={styles.subtitle}>BREAKOUT LOCAL  /  SUPRAPUNERE LIVE</Text>
        </View>

        <View style={styles.center}>
          <View style={styles.pill}>
            <View style={[styles.led, active && styles.ledOn]} />
            <Text style={styles.pillText}>{active ? 'LIVE' : session === 'STARTING' ? 'PORNIRE' : 'OPRIT'}</Text>
          </View>

          <>
          <Text style={styles.timeframe}>SA<Text style={styles.accent}>.</Text></Text>
          <Text style={[styles.expiry, {marginBottom:30}]}>SA652 · ATLAS LINIE · M5 · 180 S</Text>

          <Pressable
            accessibilityRole="button"
            accessibilityLabel={active ? 'Oprește suprapunerea LIVE' : 'Pornește suprapunerea LIVE'}
            disabled={session === 'STARTING'}
            onPress={() => { void toggleOverlay(); }}
            style={[styles.button, active && styles.buttonOn, session === 'STARTING' && styles.disabled]}
          >
            {session === 'STARTING'
              ? <ActivityIndicator color="#f6fbff" style={styles.spinner} />
              : <View style={[styles.buttonLed, active && styles.buttonLedOn]} />}
            <Text style={[styles.buttonText, active && styles.buttonTextOn]}>{active ? 'OPREȘTE LIVE' : 'PORNEȘTE LIVE'}</Text>
          </Pressable>

          <Text style={styles.status}>{status}</Text>
          {session === 'OFF' && !touchAccessStatus.startsWith('CONECTAT') && (
            <Pressable accessibilityRole="button" onPress={() => { void openAccessibility(); }} style={styles.testButton}>
              <Text style={styles.testButtonText}>VERIFICĂ ACCESIBILITATEA</Text>
            </Pressable>
          )}
          {session === 'OFF' && !touchAccessStatus.startsWith('CONECTAT') && <>
            <Pressable accessibilityRole="button" onPress={() => { void openAppSettings(); }} style={styles.testButton}>
              <Text style={styles.testButtonText}>INFORMAȚII APLICAȚIE / PERMISIUNI</Text>
            </Pressable>
            <Text style={styles.touchAccess}>Dacă Android afișează „Setare restricționată”, verifică meniul din Informații aplicație. Permisiunea se acordă în Android.</Text>
          </>}
          <Text style={styles.touchAccess}>{touchAccessStatus.startsWith('CONECTAT') ? 'ANDROID CONECTAT' : 'ANDROID NECONECTAT / ÎN VERIFICARE'}</Text>
                    </>
        </View>

        <View style={styles.footer}>
          <Text style={styles.buildInfo}>{installedBuild}</Text>
          <Pressable accessibilityRole="button" onPress={() => setDetails(v => !v)}>
            <Text style={styles.footText}>{details ? 'ASCUNDE DIAGNOSTICUL' : 'DIAGNOSTIC OPȚIONAL'}</Text>
          </Pressable>
          {details && <>
            <Text style={styles.liveDiagnostics}>{liveDiagnostics}</Text>
            {Platform.OS === 'android' && session === 'OFF' && (
              <Pressable accessibilityRole="button" onPress={() => { void openTouchTest(); }} style={styles.testButton}>
                <Text style={styles.testButtonText}>TEST ATINGERE</Text>
              </Pressable>
            )}
          </>}
          <Text style={styles.footWarning}>Intrare aproape de linia albastră. Timp 00:03:00. Exclusiv Demo.</Text>
        </View>
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  root: {flex:1,backgroundColor:'#080b10'},
  testButton: {borderWidth:1,borderColor:'#53c7de',borderRadius:10,padding:15,marginTop:8},
  touchAccess: {fontSize:10,color:'#e3bd83',textAlign:'center',marginTop:6},
  testButtonText: {color:'#53c7de',fontWeight:'bold',textAlign:'center'},
  page: {flexGrow:1,paddingHorizontal:26,justifyContent:'space-between',paddingBottom:26},
  header: {paddingTop:42,alignItems:'center'},
  titleRow: {flexDirection:'row',justifyContent:'center'},
  brand: {fontSize:31,fontWeight:'900',letterSpacing:1.1},
  brandCyan: {color:'#f3f5f8'},
  brandViolet: {color:'#f3f5f8'},
  brandPink: {color:'#39e8a3'},
  subtitle: {color:'#8293a5',fontSize:11,fontWeight:'800',letterSpacing:2.4,marginTop:10},
  center: {alignItems:'center',justifyContent:'center'},
  pill: {flexDirection:'row',alignItems:'center',marginBottom:32,backgroundColor:'#151c24',paddingHorizontal:18,paddingVertical:9,borderRadius:28},
  led: {height:9,width:9,borderRadius:5,backgroundColor:'#e4676b',marginRight:10},
  ledOn: {backgroundColor:'#39e8a3'},
  pillText: {color:'#e5edf5',fontSize:12,fontWeight:'900',letterSpacing:2},
  timeframe: {fontSize:82,color:'#f7f9fb',fontWeight:'900',letterSpacing:2},
  accent: {color:'#39e8a3'},
  expiry: {fontSize:12,color:'#90a4b7',fontWeight:'800',letterSpacing:1.5,marginTop:6},
  direction: {fontSize:22,fontWeight:'900',color:'#dce8f3',marginTop:34,letterSpacing:1},
  muted: {color:'#e8eff5',fontSize:13,fontWeight:'800',letterSpacing:1.4,marginTop:22},
  mutedDetail: {color:'#8396a9',fontSize:12,marginTop:10,marginBottom:40},
  button: {backgroundColor:'#39e8a3',minHeight:70,borderRadius:20,paddingHorizontal:24,
    width:'100%',flexDirection:'row',alignItems:'center',justifyContent:'center'},
  buttonOn: {backgroundColor:'#d94f60'},
  buttonLed: {width:11,height:11,borderRadius:6,backgroundColor:'#0a1713',marginRight:12},
  buttonLedOn: {backgroundColor:'#ffffff'},
  buttonText: {color:'#07140f',fontWeight:'900',fontSize:17,letterSpacing:.8},
  buttonTextOn: {color:'#ffffff'},
  spinner: {marginRight:12},
  disabled: {opacity:.6},
  status: {color:'#b4c2cf',fontSize:12,lineHeight:19,textAlign:'center',marginTop:23,
    minHeight:60,maxWidth:340},
  footer: {alignItems:'center',gap:8},
  footText: {color:'#8b9dae',fontWeight:'800',fontSize:10,letterSpacing:1.2},
  buildInfo: {color:'#39e8a3',fontWeight:'700',fontSize:11,textAlign:'center',marginTop:8},
  liveDiagnostics: {color:'#c5d3df',fontSize:10,textAlign:'center',lineHeight:15,maxWidth:350},
  footNote: {color:'#6f7f8f',fontSize:11,textAlign:'center',lineHeight:17},
  footWarning: {color:'#e5aa78',fontSize:10,textAlign:'center',lineHeight:15,marginTop:5},
});
