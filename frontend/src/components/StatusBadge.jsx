import React from 'react';

export default function StatusBadge({ status }) {
  const s = String(status || '').toUpperCase();
  let cls = 'badge-info';
  if (['ACTIVE', 'COMPLETED', 'DEPOSIT', 'TRANSFER_IN'].includes(s)) cls = 'badge-success';
  else if (['FROZEN', 'PENDING', 'PROCESSING'].includes(s)) cls = 'badge-warning';
  else if (['CLOSED', 'FAILED', 'WITHDRAWAL', 'TRANSFER_OUT', 'REVERSED'].includes(s)) cls = 'badge-danger';

  return <span className={`badge ${cls}`}>{s}</span>;
}
