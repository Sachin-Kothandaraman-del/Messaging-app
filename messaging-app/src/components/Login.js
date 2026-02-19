import React, { useState, useEffect } from 'react';
import axios from 'axios';
import { useNavigate } from 'react-router-dom';
import './Auth.css';

const Login = () => {
    const [form, setForm] = useState({ username: '', password: '' });
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);
    const navigate = useNavigate();

    useEffect(() => {
        // Check if user is already logged in (using sessionStorage for tab-specific sessions)
        const user = sessionStorage.getItem('user');
        if (user) {
            try {
                const userData = JSON.parse(user);
                // Verify session
                axios.get(`http://localhost:8080/users/check-session?username=${encodeURIComponent(userData.username)}`, {
                    withCredentials: true
                })
                .then(() => {
                    console.log('User already logged in, redirecting to chats');
                    navigate('/chats');
                })
                .catch(() => {
                    console.log('Invalid session, clearing session storage');
                    sessionStorage.removeItem('user');
                });
            } catch (e) {
                console.error('Error parsing user data:', e);
                sessionStorage.removeItem('user');
            }
        }
    }, [navigate]);

    const handleSubmit = async (e) => {
        e.preventDefault();
        setError('');
        setLoading(true);

        // Basic validation
        if (!form.username.trim()) {
            setError('Username is required');
            setLoading(false);
            return;
        }
        if (!form.password.trim()) {
            setError('Password is required');
            setLoading(false);
            return;
        }
        
        try {
            console.log('Attempting login with username:', form.username);
            
            // First check if the server is accessible
            try {
                await axios.get('http://localhost:8080/users/check-session', {
                    params: { username: 'health-check' },
                    timeout: 5000
                });
            } catch (error) {
                if (!error.response) {
                    console.error('Server connection error:', error);
                    setError('Unable to connect to server. Please try again later.');
                    setLoading(false);
                    return;
                }
            }

            const response = await axios.post('http://localhost:8080/users/login', {
                username: form.username.trim(),
                password: form.password.trim()
            }, {
                withCredentials: true,
                timeout: 5000
            });
            
            console.log('Login successful:', { username: response.data.username, id: response.data.id });
            sessionStorage.setItem('user', JSON.stringify(response.data));
            navigate('/chats');
        } catch (error) {
            console.error('Login error:', {
                message: error.message,
                status: error.response?.status,
                data: error.response?.data,
                code: error.code
            });

            if (error.code === 'ECONNABORTED') {
                setError('Request timed out. Please try again.');
            } else if (!error.response) {
                setError('Network error. Please check your connection.');
            } else {
                setError(error.response?.data || 'Login failed. Please check your username and password.');
            }
            sessionStorage.removeItem('user');
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="auth-container">
            <h2>Login</h2>
            {error && <div className="error-message">{error}</div>}
            <form onSubmit={handleSubmit} className="auth-form">
                <input
                    type="text"
                    value={form.username}
                    onChange={(e) => setForm({ ...form, username: e.target.value })}
                    placeholder="Username"
                    className="input-field"
                    required
                    disabled={loading}
                />
                <input
                    type="password"
                    value={form.password}
                    onChange={(e) => setForm({ ...form, password: e.target.value })}
                    placeholder="Password"
                    className="input-field"
                    required
                    disabled={loading}
                />
                <button 
                    type="submit" 
                    className="submit-button"
                    disabled={loading}
                >
                    {loading ? 'Logging in...' : 'Login'}
                </button>
            </form>
            <p className="auth-link">
                Don't have an account? <span onClick={() => navigate('/signup')}>Sign up</span>
            </p>
        </div>
    );
};

export default Login; 