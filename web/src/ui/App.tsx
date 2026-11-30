import { useEffect, useState } from 'preact/hooks';
import { unpair } from '../api';
import { readLaunch, redirectTarget } from '../qr';
import { autolockShown, chooseSafari, markAutolockShown, pairedHost, rememberHost, safariChosen } from '../storage';
import { text } from '../strings';
import { Message } from './common';
import { Install } from './Install';
import { Live } from './Live';
import { Pair } from './Pair';

type Screen =
  | { kind: 'starting' }
  | { kind: 'install' }
  | { kind: 'pair'; code: string | null }
  | { kind: 'autolock' }
  | { kind: 'live' }
  | { kind: 'unpaired'; host: string };

export function isStandalone(): boolean {
  return navigator.standalone === true || window.matchMedia('(display-mode: standalone)').matches;
}

function afterInstall(code: string | null): Screen {
  return pairedHost() !== null ? { kind: 'live' } : { kind: 'pair', code };
}

export function App() {
  const [screen, setScreen] = useState<Screen>({ kind: 'starting' });
  const [code] = useState(() => readLaunch(window.location.search).code);

  useEffect(() => {
    let active = true;
    redirectTarget(window.location, (url, init) => fetch(url, init)).then(
      (target) => {
        if (!active) {
          return;
        }
        if (target) {
          window.location.replace(target);
          return;
        }
        if (window.location.search) {
          window.history.replaceState(null, '', '/');
        }
        setScreen(!isStandalone() && !safariChosen() ? { kind: 'install' } : afterInstall(code));
      },
      () => setScreen(afterInstall(code)),
    );
    return () => {
      active = false;
    };
  }, []);

  switch (screen.kind) {
    case 'starting':
      return null;
    case 'install':
      return (
        <Install
          onSkip={() => {
            chooseSafari();
            setScreen(afterInstall(code));
          }}
        />
      );
    case 'pair':
      return (
        <Pair
          initialCode={screen.code}
          onPaired={(host) => {
            rememberHost(host);
            setScreen(autolockShown() ? { kind: 'live' } : { kind: 'autolock' });
          }}
        />
      );
    case 'autolock':
      return (
        <Message title={text.autolockTitle} body={text.autolockBody}>
          <button
            class="primary-button"
            onClick={() => {
              markAutolockShown();
              setScreen({ kind: 'live' });
            }}
          >
            {text.autolockDone}
          </button>
        </Message>
      );
    case 'unpaired':
      return (
        <Message title={text.unpaired(screen.host)} top={<span class="dot danger" />}>
          <button class="primary-button" onClick={() => setScreen({ kind: 'pair', code: null })}>
            {text.reconnect}
          </button>
        </Message>
      );
    default:
      return (
        <Live
          onUnpaired={(host) => {
            const name = host || pairedHost() || '';
            rememberHost(null);
            setScreen({ kind: 'unpaired', host: name });
          }}
          onUnpair={() => {
            unpair().then(() => {
              rememberHost(null);
              setScreen({ kind: 'pair', code: null });
            });
          }}
        />
      );
  }
}