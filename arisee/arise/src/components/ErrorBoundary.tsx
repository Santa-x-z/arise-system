import React from 'react';

interface State {
  hasError: boolean;
  message: string;
}

export class ErrorBoundary extends React.Component<{ children: React.ReactNode }, State> {
  constructor(props: { children: React.ReactNode }) {
    super(props);
    this.state = { hasError: false, message: '' };
  }

  static getDerivedStateFromError(error: Error): State {
    return {
      hasError: true,
      message: error.message || 'An unexpected system error occurred.',
    };
  }

  override render() {
    if (this.state.hasError) {
      return (
        <div className="min-h-screen bg-[#080B12] text-white flex items-center justify-center p-6">
          <div className="arise-glass-elevated max-w-md w-full rounded-2xl p-6 space-y-4">
            <h1 className="font-display text-xl font-bold text-[#91E8FF]">System Recovery Required</h1>
            <p className="text-sm text-[#8B9BB4] leading-relaxed">
              ARISE caught an unexpected error while syncing state.
            </p>
            <div className="rounded-xl bg-[#080B12]/80 border border-[#42BFFF]/15 p-3 text-xs font-mono-tabular text-[#8B9BB4] break-words">
              {this.state.message}
            </div>
            <button
              type="button"
              onClick={() => {
                this.setState({ hasError: false, message: '' });
                window.location.reload();
              }}
              className="w-full min-h-[44px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm hover:bg-[#91E8FF] transition-colors"
            >
              Reload ARISE
            </button>
          </div>
        </div>
      );
    }

    return this.props.children;
  }
}
