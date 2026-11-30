import { useEffect, useRef, useState } from 'preact/hooks';
import { pair, type PairResult } from '../api';
import { isIpad } from '../device';
import { deviceId } from '../storage';
import { text } from '../strings';
import { Glyph, Message } from './common';

function deviceName(): string {
  return isIpad(navigator.userAgent, 'ontouchend' in document) ? text.deviceName : text.browserName;
}

export function Pair({ initialCode, onPaired }: { initialCode: string | null; onPaired: (host: string) => void }) {
  const [code, setCode] = useState(initialCode ?? '');
  const [working, setWorking] = useState(false);
  const [error, setError] = useState<PairResult | null>(null);
  const input = useRef<HTMLInputElement>(null);

  const submit = async (value: string) => {
    if (value.length !== 6 || working) {
      return;
    }
    setWorking(true);
    setError(null);
    const result = await pair(value, { id: deviceId(), name: deviceName(), version: __APP_VERSION__ });
    setWorking(false);
    if (result.result === 'paired') {
      onPaired(result.host ?? '');
    } else {
      setError(result.result);
      setCode('');
      if (input.current) {
        input.current.focus();
      }
    }
  };

  useEffect(() => {
    if (initialCode) {
      submit(initialCode);
    } else if (input.current) {
      input.current.focus();
    }
  }, []);

  const message =
    error === 'invalidCode' ? text.pairInvalid : error === 'tooManyAttempts' ? text.pairBlocked : error === 'offline' ? text.pairOffline : null;

  return (
    <Message title={text.pairTitle} body={text.pairBody} top={<Glyph />}>
      <form
        class="pair-form"
        onSubmit={(event) => {
          event.preventDefault();
          submit(code);
        }}
      >
        <label class="field-label" for="code">
          {text.pairCode}
        </label>
        <input
          id="code"
          ref={input}
          class="code-input"
          inputMode="numeric"
          pattern="[0-9]*"
          autoComplete="one-time-code"
          maxLength={6}
          value={code}
          disabled={working}
          onInput={(event) => {
            const digits = (event.currentTarget as HTMLInputElement).value.replace(/\D/g, '').slice(0, 6);
            setCode(digits);
            if (digits.length === 6) {
              submit(digits);
            }
          }}
        />
        {message ? (
          <p class="notice" role="alert">
            {message}
          </p>
        ) : null}
        <button class="primary-button" type="submit" disabled={working || code.length !== 6}>
          {working ? text.pairWorking : text.pairSubmit}
        </button>
      </form>
    </Message>
  );
}