import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Landmark, Sun, Moon } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';

export default function RegisterPage() {
  const { register } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    username: '', email: '', password: '',
    firstName: '', lastName: '', phone: '', address: '', dateOfBirth: '',
  });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const onChange = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await register({ ...form, dateOfBirth: form.dateOfBirth || null });
      navigate('/');
    } catch (err) {
      setError(err.response?.data?.message || 'Registration failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page">
      <button
        type="button"
        onClick={toggleTheme}
        className="btn btn-secondary btn-sm auth-theme-toggle"
        title={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
      >
        {theme === 'dark' ? <Sun size={14} /> : <Moon size={14} />}
        {theme === 'dark' ? 'Light' : 'Dark'}
      </button>
      <div className="auth-card" style={{ maxWidth: 480 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 18 }}>
          <div className="brand-mark"><Landmark size={17} /></div>
          <span style={{ fontWeight: 700, fontSize: '1.15rem' }}>FinTrust</span>
        </div>

        <h1 style={{ fontSize: '1.25rem', fontWeight: 700, marginBottom: 4 }}>Create your customer profile</h1>
        <p style={{ fontSize: 13.5, color: 'var(--text-muted)', marginBottom: 18 }}>
          Complete the form below to open your online banking profile.
        </p>

        {error && <div className="alert alert-error">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="grid grid-2" style={{ gap: 12 }}>
            <div className="form-group">
              <label className="form-label">First Name<span className="required-star" aria-hidden="true">*</span></label>
              <input className="input" name="firstName" value={form.firstName} onChange={onChange} required />
            </div>
            <div className="form-group">
              <label className="form-label">Last Name<span className="required-star" aria-hidden="true">*</span></label>
              <input className="input" name="lastName" value={form.lastName} onChange={onChange} required />
            </div>
          </div>
          <div className="grid grid-2" style={{ gap: 12 }}>
            <div className="form-group">
              <label className="form-label">Username<span className="required-star" aria-hidden="true">*</span></label>
              <input className="input" name="username" value={form.username} onChange={onChange} required />
            </div>
            <div className="form-group">
              <label className="form-label">Phone<span className="required-star" aria-hidden="true">*</span></label>
              <input className="input" name="phone" value={form.phone} onChange={onChange} placeholder="+1-555-010-9999" required />
            </div>
          </div>
          <div className="form-group">
            <label className="form-label">Email<span className="required-star" aria-hidden="true">*</span></label>
            <input className="input" type="email" name="email" value={form.email} onChange={onChange} required />
          </div>
          <div className="form-group">
            <label className="form-label">Password<span className="required-star" aria-hidden="true">*</span></label>
            <input className="input" type="password" name="password" value={form.password} onChange={onChange} minLength={6} required />
          </div>
          <div className="grid grid-2" style={{ gap: 12 }}>
            <div className="form-group">
              <label className="form-label">Address</label>
              <input className="input" name="address" value={form.address} onChange={onChange} />
            </div>
            <div className="form-group">
              <label className="form-label">Date of Birth</label>
              <input className="input" type="date" name="dateOfBirth" value={form.dateOfBirth} onChange={onChange} />
            </div>
          </div>

          <button className="btn btn-primary" style={{ width: '100%', padding: '10px 14px' }} disabled={loading}>
            {loading ? 'Creating account...' : 'Create account'}
          </button>
        </form>

        <p style={{ marginTop: 18, fontSize: 13, color: 'var(--text-muted)', textAlign: 'center' }}>
          Already registered?{' '}
          <Link to="/login" style={{ color: 'var(--primary)', fontWeight: 600 }}>
            Sign in
          </Link>
        </p>
      </div>
    </div>
  );
}
