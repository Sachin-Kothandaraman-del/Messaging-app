import React, { useState } from 'react';
import axios from 'axios';
import { useNavigate } from 'react-router-dom';
import './AccountSettings.css';

const AccountSettings = () => {
    const [form, setForm] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' });
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');
    const [loading, setLoading] = useState(false);
    const navigate = useNavigate();

    const handlePasswordChange = async (e) => {
        e.preventDefault();
        setError('');
        setSuccess('');
        setLoading(true);

        if (form.newPassword !== form.confirmPassword) {
            setError('New passwords do not match');
            setLoading(false);
            return;
        }

        try {
            const user = JSON.parse(sessionStorage.getItem('user') || 'null');
            if (!user) {
                navigate('/login');
                return;
            }

            const response = await axios.put('http://localhost:8080/users/update', {
                password: form.newPassword
            }, {
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Bearer ${user.username}`
                }
            });

            if (response.status === 200) {
                setSuccess('Password changed successfully');
                setForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
            }
        } catch (error) {
            setError(error.response?.data || 'Failed to change password');
        } finally {
            setLoading(false);
        }
    };

    const handleDeleteAccount = async () => {
        const confirmed = window.confirm(
            'Are you sure you want to delete your account? This action cannot be undone.'
        );

        if (!confirmed) return;

        try {
            setLoading(true);
            const user = JSON.parse(sessionStorage.getItem('user') || 'null');
            if (!user) {
                navigate('/login');
                return;
            }

            const response = await axios.delete('http://localhost:8080/users/delete', {
                headers: {
                    'Authorization': `Bearer ${user.username}`
                }
            });

            if (response.status === 200) {
                sessionStorage.removeItem('user');
                navigate('/login');
            }
        } catch (error) {
            setError(error.response?.data || 'Failed to delete account');
            setLoading(false);
        }
    };

    return (
        <div className="account-settings-container">
            <h2>Account Settings</h2>
            
            {error && <div className="error-message">{error}</div>}
            {success && <div className="success-message">{success}</div>}
            
            <div className="settings-section">
                <h3>Change Password</h3>
                <form onSubmit={handlePasswordChange} className="password-form">
                    <input
                        type="password"
                        value={form.currentPassword}
                        onChange={(e) => setForm({ ...form, currentPassword: e.target.value })}
                        placeholder="Current Password"
                        required
                        disabled={loading}
                    />
                    <input
                        type="password"
                        value={form.newPassword}
                        onChange={(e) => setForm({ ...form, newPassword: e.target.value })}
                        placeholder="New Password"
                        required
                        disabled={loading}
                    />
                    <input
                        type="password"
                        value={form.confirmPassword}
                        onChange={(e) => setForm({ ...form, confirmPassword: e.target.value })}
                        placeholder="Confirm New Password"
                        required
                        disabled={loading}
                    />
                    <button 
                        type="submit" 
                        className="change-password-btn"
                        disabled={loading}
                    >
                        {loading ? 'Changing Password...' : 'Change Password'}
                    </button>
                </form>
            </div>

            <div className="settings-section">
                <h3>Delete Account</h3>
                <p className="warning-text">
                    Warning: This action cannot be undone. All your data will be permanently deleted.
                </p>
                <button 
                    onClick={handleDeleteAccount}
                    className="delete-account-btn"
                    disabled={loading}
                >
                    {loading ? 'Deleting Account...' : 'Delete Account'}
                </button>
            </div>
        </div>
    );
};

export default AccountSettings; 