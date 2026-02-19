import React, { useState, useEffect } from 'react';
import axios from 'axios';
import { useNavigate } from 'react-router-dom';
import './Profile.css';

const PERSONALITIES = [
    { value: 'batman', label: 'Batman' },
    { value: 'joker', label: 'Joker' },
    { value: 'superman', label: 'Superman' },
    { value: 'iron man', label: 'Iron Man' },
    { value: 'gordon', label: 'Gordon (Neutral)' },
    { value: 'neutral', label: 'Neutral' }
];

const Profile = () => {
    const [user, setUser] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');
    const [editing, setEditing] = useState(false);
    const [form, setForm] = useState({ email: '', personality: '', phonenumber: '' });
    const navigate = useNavigate();

    useEffect(() => {
        const loadUser = async () => {
            try {
                const userData = JSON.parse(sessionStorage.getItem('user') || 'null');
                if (!userData) {
                    navigate('/login');
                    return;
                }

                // Fetch latest user data
                const response = await axios.get(`http://localhost:8080/users/${userData.id}`);
                setUser(response.data);
                setForm({
                    email: response.data.email || '',
                    personality: response.data.personality || 'neutral',
                    phonenumber: response.data.phonenumber || ''
                });
            } catch (error) {
                console.error('Error loading user:', error);
                setError('Failed to load profile');
            } finally {
                setLoading(false);
            }
        };

        loadUser();
    }, [navigate]);

    const handleUpdate = async (e) => {
        e.preventDefault();
        setError('');
        setSuccess('');

        try {
            const response = await axios.put('http://localhost:8080/users/update', {
                username: user.username,
                email: form.email,
                personality: form.personality,
                phonenumber: form.phonenumber ? parseInt(form.phonenumber) : null
            });

            if (response.status === 200) {
                setUser(response.data);
                sessionStorage.setItem('user', JSON.stringify(response.data));
                setSuccess('Profile updated successfully');
                setEditing(false);
            }
        } catch (error) {
            setError(error.response?.data || 'Failed to update profile');
        }
    };

    const handlePersonalityChange = async (newPersonality) => {
        try {
            const response = await axios.put('http://localhost:8080/users/update-personality', {
                username: user.username,
                personality: newPersonality
            });

            if (response.status === 200) {
                setUser(response.data);
                setForm({ ...form, personality: newPersonality });
                sessionStorage.setItem('user', JSON.stringify(response.data));
                setSuccess('Personality updated successfully');
                setTimeout(() => setSuccess(''), 3000);
            }
        } catch (error) {
            setError(error.response?.data || 'Failed to update personality');
        }
    };

    if (loading) {
        return <div className="profile-container"><div className="loading">Loading profile...</div></div>;
    }

    if (!user) {
        return null;
    }

    return (
        <div className="profile-container">
            <div className="profile-header">
                <h2>Profile</h2>
                <button 
                    className="edit-btn"
                    onClick={() => setEditing(!editing)}
                >
                    {editing ? 'Cancel' : 'Edit'}
                </button>
            </div>

            {error && <div className="error-message">{error}</div>}
            {success && <div className="success-message">{success}</div>}

            <div className="profile-content">
                <div className="profile-section">
                    <div className="profile-avatar">
                        <div className="avatar-circle">
                            {user.username.charAt(0).toUpperCase()}
                        </div>
                    </div>
                    <h3>{user.username}</h3>
                    {user.isBot && <span className="bot-badge">Bot</span>}
                </div>

                {editing ? (
                    <form onSubmit={handleUpdate} className="profile-form">
                        <div className="form-group">
                            <label>Email</label>
                            <input
                                type="email"
                                value={form.email}
                                onChange={(e) => setForm({ ...form, email: e.target.value })}
                                required
                            />
                        </div>

                        <div className="form-group">
                            <label>Phone Number</label>
                            <input
                                type="tel"
                                value={form.phonenumber || ''}
                                onChange={(e) => setForm({ ...form, phonenumber: e.target.value })}
                                placeholder="Optional"
                            />
                        </div>

                        <div className="form-group">
                            <label>Personality</label>
                            <select
                                value={form.personality}
                                onChange={(e) => setForm({ ...form, personality: e.target.value })}
                            >
                                {PERSONALITIES.map(p => (
                                    <option key={p.value} value={p.value}>{p.label}</option>
                                ))}
                            </select>
                        </div>

                        <button type="submit" className="save-btn">Save Changes</button>
                    </form>
                ) : (
                    <div className="profile-details">
                        <div className="detail-row">
                            <span className="detail-label">Email:</span>
                            <span className="detail-value">{user.email || 'Not set'}</span>
                        </div>
                        <div className="detail-row">
                            <span className="detail-label">Phone:</span>
                            <span className="detail-value">{user.phonenumber || 'Not set'}</span>
                        </div>
                        <div className="detail-row">
                            <span className="detail-label">Personality:</span>
                            <span className="detail-value">
                                {PERSONALITIES.find(p => p.value === user.personality)?.label || user.personality || 'Not set'}
                            </span>
                            {user.isBot && (
                                <select
                                    value={user.personality || 'neutral'}
                                    onChange={(e) => handlePersonalityChange(e.target.value)}
                                    className="personality-select"
                                >
                                    {PERSONALITIES.map(p => (
                                        <option key={p.value} value={p.value}>{p.label}</option>
                                    ))}
                                </select>
                            )}
                        </div>
                        <div className="detail-row">
                            <span className="detail-label">User ID:</span>
                            <span className="detail-value">{user.id}</span>
                        </div>
                    </div>
                )}
            </div>
        </div>
    );
};

export default Profile;
