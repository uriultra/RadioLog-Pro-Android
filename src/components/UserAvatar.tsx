import React from 'react';
import { User } from 'lucide-react';

interface UserAvatarProps {
  name?: string;
  avatarUrl?: string | null;
  className?: string;
  size?: 'xs' | 'sm' | 'md' | 'lg';
}

function getInitials(name?: string): string {
  if (!name || !name.trim()) return '';
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) {
    return parts[0].slice(0, 2);
  }
  return (parts[0][0] || '') + (parts[parts.length - 1][0] || '');
}

/**
 * Validates that an avatar URL is a legitimate user-provided image
 * and not a fictional stock photo or placeholder service.
 */
function isFictionalOrPlaceholderUrl(url?: string | null): boolean {
  if (!url || typeof url !== 'string') return true;
  const trimmed = url.trim().toLowerCase();
  if (!trimmed) return true;

  // Filter out known fictional/stock photo domains and placeholder generators
  const blockedPatterns = [
    'unsplash.com',
    'images.unsplash',
    'pravatar.cc',
    'dicebear.com',
    'placeholder',
    'lorempixel',
    'randomuser.me',
    'via.placeholder',
    'placekitten',
    'ui-avatars.com',
    'gravatar.com/avatar/00000000000000000000000000000000',
    'default_avatar',
    'sample-avatar'
  ];

  return blockedPatterns.some((pattern) => trimmed.includes(pattern));
}

export const UserAvatar: React.FC<UserAvatarProps> = ({
  name = '',
  avatarUrl,
  className = '',
  size = 'md'
}) => {
  const [imgError, setImgError] = React.useState(false);

  // Check if avatarUrl is a genuine, valid non-fictional image URL
  const hasRealImage = Boolean(
    avatarUrl &&
    typeof avatarUrl === 'string' &&
    avatarUrl.trim().length > 0 &&
    !isFictionalOrPlaceholderUrl(avatarUrl) &&
    !imgError
  );

  const sizeClasses = {
    xs: 'w-7 h-7 text-[11px]',
    sm: 'w-8 h-8 text-xs',
    md: 'w-9 h-9 text-xs',
    lg: 'w-11 h-11 text-sm'
  };

  const iconSizes = {
    xs: 'w-3.5 h-3.5',
    sm: 'w-4 h-4',
    md: 'w-4.5 h-4.5',
    lg: 'w-5 h-5'
  };

  const initials = getInitials(name);

  if (hasRealImage) {
    return (
      <img
        src={avatarUrl!}
        alt={name || 'Avatar'}
        onError={() => setImgError(true)}
        className={`${sizeClasses[size]} rounded-full object-cover shrink-0 ${className}`}
      />
    );
  }

  return (
    <div
      className={`${sizeClasses[size]} rounded-full bg-slate-100 text-slate-700 font-bold flex items-center justify-center shrink-0 border border-slate-200/80 uppercase select-none ${className}`}
      title={name}
      aria-label={name}
    >
      {initials ? (
        <span>{initials}</span>
      ) : (
        <User className={`${iconSizes[size]} text-slate-500`} />
      )}
    </div>
  );
};

