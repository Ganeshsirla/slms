/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        cream: '#faf8f3',
        ink: {
          50: '#f7f8f9',
          100: '#eceef1',
          200: '#d8dce3',
          300: '#b6bdc9',
          400: '#8b95a5',
          500: '#6b7686',
          600: '#545d6b',
          700: '#434a55',
          800: '#2b3038',
          900: '#161a20',
        },
        brand: {
          50: '#eef2ff',
          100: '#e0e7ff',
          200: '#c7d2fe',
          300: '#a5b4fc',
          400: '#818cf8',
          500: '#6366f1',
          600: '#4f46e5',
          700: '#4338ca',
          800: '#3730a3',
          900: '#312e81',
        },
      },
      fontFamily: {
        display: ['"Iowan Old Style"', '"Palatino Linotype"', 'Palatino', 'Georgia', 'serif'],
        sans: ['Inter', 'ui-sans-serif', 'system-ui', '-apple-system', 'Segoe UI', 'sans-serif'],
      },
      boxShadow: {
        card: '0 1px 2px rgba(22, 26, 32, 0.05), 0 10px 30px -18px rgba(22, 26, 32, 0.35)',
      },
    },
  },
  plugins: [],
};
