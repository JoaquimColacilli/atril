import { text } from '../strings';
import { Glyph, Message } from './common';

export function Install({ onSkip }: { onSkip: () => void }) {
  return (
    <Message title={text.installTitle} body={text.installBody} top={<Glyph />}>
      <ol class="steps">
        <li>{text.installShare}</li>
        <li>{text.installAdd}</li>
        <li>{text.installOpen}</li>
      </ol>
      <button class="secondary-button" onClick={onSkip}>
        {text.installSkip}
      </button>
    </Message>
  );
}