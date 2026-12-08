import { initials } from '../utils/format.js';

const palettes = [
  ['#4338ca', '#818cf8'],
  ['#0f766e', '#5eead4'],
  ['#9a3412', '#fdba74'],
  ['#7c2d12', '#fca5a5'],
  ['#1e3a8a', '#93c5fd'],
  ['#4c1d95', '#c4b5fd'],
  ['#065f46', '#6ee7b7'],
  ['#831843', '#f9a8d4'],
];

export default function BookCover({ title = '', coverUrl, className = 'h-48 w-full', compact = false }) {
  const hash = [...title].reduce((sum, char) => sum + char.charCodeAt(0), 0);
  const [from, to] = palettes[hash % palettes.length];

  return (
    <div
      className={`relative flex items-center justify-center overflow-hidden ${className}`}
      style={{ backgroundImage: `linear-gradient(140deg, ${from}, ${to})` }}
      aria-hidden="true"
    >
      {coverUrl ? (
        <img
          src={coverUrl}
          alt=""
          className="h-full w-full object-cover"
          onError={(event) => {
            event.currentTarget.style.display = 'none';
          }}
        />
      ) : null}
      <span
        className={`absolute font-display font-bold text-white/95 ${
          compact ? 'text-lg' : 'text-3xl'
        }`}
      >
        {initials(title)}
      </span>
      <span className="absolute inset-x-0 bottom-0 h-1.5 bg-white/25" />
      <span className="absolute left-2 top-0 h-full w-1.5 bg-black/10" />
    </div>
  );
}
