export default function AcademiaXLogo({ showTagline = false, lightText = false, size = 'md' }) {
  const iconSize = size === 'lg' ? 'w-11 h-11' : size === 'sm' ? 'w-8 h-8' : 'w-10 h-10';
  const titleSize = size === 'lg' ? 'text-2xl' : size === 'sm' ? 'text-base' : 'text-lg';

  return (
    <div className="inline-flex items-center gap-3 select-none">
      <svg
        className={`${iconSize} shrink-0 drop-shadow-xs`}
        viewBox="0 0 64 64"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        aria-hidden="true"
      >
        <rect width="64" height="64" rx="16" fill="#4F46E5" />
        <path
          d="M32 14L11 24.5L32 35L53 24.5L32 14Z"
          fill="#FFFFFF"
          fillOpacity="0.95"
        />
        <path
          d="M19 30V42.5C19 46.2 24.8 49 32 49C39.2 49 45 46.2 45 42.5V30"
          stroke="#E0E7FF"
          strokeWidth="3"
          strokeLinecap="round"
        />
        <path d="M49 26.5V39" stroke="#C7D2FE" strokeWidth="2.5" strokeLinecap="round" />
        <circle cx="49" cy="41.5" r="2.5" fill="#FFFFFF" />
      </svg>
      <div className="min-w-0">
        <span
          className={`${titleSize} font-bold tracking-tight block leading-none ${
            lightText ? 'text-white' : 'text-slate-900 dark:text-white'
          }`}
        >
          Academia<span className="text-indigo-500">X</span>
        </span>
        {showTagline && (
          <span
            className={`block text-[11px] font-medium mt-1 ${
              lightText ? 'text-indigo-200/90' : 'text-slate-500 dark:text-slate-400'
            }`}
          >
            Your Future. Your Courses. Your Success.
          </span>
        )}
      </div>
    </div>
  );
}
