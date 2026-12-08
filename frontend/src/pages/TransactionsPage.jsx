import React, { useEffect, useState } from 'react';
import api from '../api/axiosClient';
import StatusBadge from '../components/StatusBadge';

export default function TransactionsPage() {
  const [accounts, setAccounts] = useState([]);
  const [selectedAccount, setSelectedAccount] = useState('ALL');
  const [query, setQuery] = useState('');
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    api.get('/accounts').then((res) => setAccounts(res.data || []));
  }, []);

  useEffect(() => {
    setLoading(true);
    const url = selectedAccount === 'ALL'
      ? '/transactions/my?size=50'
      : `/transactions/account/${selectedAccount}?size=50`;
    api.get(url)
      .then((res) => setTransactions(res.data?.content || []))
      .finally(() => setLoading(false));
  }, [selectedAccount]);

  const filtered = transactions.filter((tx) => {
    if (!query.trim()) return true;
    const q = query.toLowerCase();
    return (
      tx.referenceNumber?.toLowerCase().includes(q) ||
      tx.transactionType?.toLowerCase().includes(q) ||
      tx.description?.toLowerCase().includes(q) ||
      tx.accountNumber?.toLowerCase().includes(q)
    );
  });

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Transactions</h1>
          <p className="page-subtitle">Review your account activity and reference numbers</p>
        </div>
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <input
            className="input"
            style={{ width: 220 }}
            placeholder="Filter by reference or note"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
          <select className="select" style={{ width: 220 }} value={selectedAccount} onChange={(e) => setSelectedAccount(e.target.value)}>
            <option value="ALL">All Accounts</option>
            {accounts.map((a) => (
              <option key={a.id} value={a.accountNumber}>{a.accountNumber} ({a.accountType})</option>
            ))}
          </select>
        </div>
      </div>

      <div className="card" style={{ padding: 0, overflow: 'hidden' }}>
        {loading ? (
          <p style={{ padding: 20 }}>Loading transactions...</p>
        ) : filtered.length === 0 ? (
          <p style={{ padding: 20, color: 'var(--text-muted)' }}>No transactions found.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Reference</th>
                  <th>Account</th>
                  <th>Type</th>
                  <th>Counterparty</th>
                  <th style={{ textAlign: 'right' }}>Amount</th>
                  <th style={{ textAlign: 'right' }}>Balance</th>
                  <th>Status</th>
                  <th>Description</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((tx) => (
                  <tr key={tx.id}>
                    <td style={{ whiteSpace: 'nowrap' }}>{new Date(tx.createdAt).toLocaleString()}</td>
                    <td className="mono" style={{ fontSize: 12.5 }}>{tx.referenceNumber}</td>
                    <td className="mono">{tx.accountNumber}</td>
                    <td><StatusBadge status={tx.transactionType} /></td>
                    <td className="mono">{tx.counterpartyAccountNumber || '—'}</td>
                    <td className="tabular" style={{ textAlign: 'right', fontWeight: 600 }}>${Number(tx.amount).toFixed(2)}</td>
                    <td className="tabular" style={{ textAlign: 'right' }}>${Number(tx.balanceAfter).toFixed(2)}</td>
                    <td><StatusBadge status={tx.status} /></td>
                    <td>{tx.description}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
