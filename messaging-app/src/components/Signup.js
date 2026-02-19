import React, { useState } from 'react';
import axios from 'axios';
import { useNavigate } from 'react-router-dom';
import './Auth.css';

const Signup = () => {
    const [form, setForm] = useState({
        username: '',
        password: '',
        email: '',
        phonenumberStr: '',
        isBot: false,
        personality: ''
    });
    const [error, setError] = useState('');
    const navigate = useNavigate();
    const [showPersonalitySearch, setShowPersonalitySearch] = useState(false);
    const [searchTerm, setSearchTerm] = useState('');

    // Available personalities list
    const personalities = [
        'batman',
        'joker',
        'superman',
        'iron man',
        'gordon'
    ];

    // Filter personalities based on search term
    const filteredPersonalities = searchTerm.trim() === '' ? [] : personalities
        .filter(personality => {
            const search = searchTerm.toLowerCase();
            const name = personality.toLowerCase();
            
            // Split search term into characters for progressive matching
            const searchChars = search.split('');
            let currentIndex = 0;
            
            // Check if characters appear in sequence in the name
            for (let char of searchChars) {
                const charIndex = name.indexOf(char, currentIndex);
                if (charIndex === -1) return false;
                currentIndex = charIndex + 1;
            }
            
            return true;
        })
        .sort((a, b) => {
            const aName = a.toLowerCase();
            const bName = b.toLowerCase();
            const search = searchTerm.toLowerCase();
            
            // Prioritize exact matches at the start
            const aStartsWith = aName.startsWith(search);
            const bStartsWith = bName.startsWith(search);
            
            if (aStartsWith && !bStartsWith) return -1;
            if (!aStartsWith && bStartsWith) return 1;
            
            // Then sort by name length (shorter names first)
            return aName.length - bName.length;
        });

    const handleSubmit = async (e) => {
        e.preventDefault();
        setError('');
        
        // Basic frontend validation
        if (!form.username.trim()) {
            setError('Username is required');
            return;
        }
        if (!form.password.trim()) {
            setError('Password is required');
            return;
        }
        if (!form.email.trim()) {
            setError('Email is required');
            return;
        }
        if (!form.phonenumberStr.trim()) {
            setError('Phone number is required');
            return;
        }

        // Email format validation
        const emailRegex = /^[A-Za-z0-9+_.-]+@(.+)$/;
        if (!emailRegex.test(form.email)) {
            setError('Invalid email format');
            return;
        }

        // Phone number format validation
        const phoneRegex = /^[0-9]+$/;
        const cleanedPhoneNumber = form.phonenumberStr.replace(/[^0-9]/g, '');
        if (!phoneRegex.test(cleanedPhoneNumber)) {
            setError('Phone number must contain only numbers');
            return;
        }
        
        try {
            const requestData = {
                ...form,
                phonenumberStr: cleanedPhoneNumber,
                isBot: form.isBot || false,
                personality: form.personality || ''
            };
            
            console.log('Sending signup request with data:', {
                ...requestData,
                password: requestData.password ? '****' : 'empty' // Log password status without revealing it
            });
            
            // Log request headers
            console.log('Request headers:', {
                'Content-Type': 'application/json'
            });
            
            const response = await axios.post('http://localhost:8080/users', requestData);
            
            if (response.data) {
                console.log('Signup successful:', response.data);
                navigate('/login');
            }
        } catch (error) {
            console.error('Signup error details:', {
                error: error.message,
                response: error.response?.data,
                status: error.response?.status,
                headers: error.response?.headers,
                request: error.request
            });
            const errorMessage = error.response?.data || 'Signup failed. Please try again.';
            setError(Array.isArray(errorMessage) ? errorMessage[0] : errorMessage);
        }
    };

    const handlePersonalitySelect = (personality) => {
        setForm(prev => ({ ...prev, personality }));
        setShowPersonalitySearch(false);
        setSearchTerm('');
    };

    return (
        <div className="auth-container">
            <h2>Sign Up</h2>
            {error && <div className="error-message">{error}</div>}
            <form onSubmit={handleSubmit} className="auth-form">
                <input
                    type="text"
                    value={form.username}
                    onChange={(e) => setForm({ ...form, username: e.target.value })}
                    placeholder="Username"
                    className="input-field"
                    required
                />
                <input
                    type="password"
                    value={form.password}
                    onChange={(e) => setForm({ ...form, password: e.target.value })}
                    placeholder="Password"
                    className="input-field"
                    required
                />
                <input
                    type="email"
                    value={form.email}
                    onChange={(e) => setForm({ ...form, email: e.target.value })}
                    placeholder="Email"
                    className="input-field"
                    required
                />
                <input
                    type="tel"
                    value={form.phonenumberStr}
                    onChange={(e) => setForm({ ...form, phonenumberStr: e.target.value })}
                    placeholder="Phone Number (numbers only)"
                    className="input-field"
                    required
                />
                
                <div className="personality-field">
                    <input
                        type="text"
                        value={form.personality}
                        onClick={() => setShowPersonalitySearch(true)}
                        placeholder="Click to select personality (optional)"
                        className="input-field"
                        readOnly
                    />
                    {showPersonalitySearch && (
                        <div className="personality-search-modal">
                            <div className="personality-search-content">
                                <div className="search-header">
                                    <h3>Select Personality</h3>
                                    <button 
                                        type="button" 
                                        className="close-button"
                                        onClick={() => {
                                            setShowPersonalitySearch(false);
                                            setSearchTerm('');
                                        }}
                                    >
                                        ×
                                    </button>
                                </div>
                                <div className="search-field">
                                    <input
                                        type="text"
                                        value={searchTerm}
                                        onChange={(e) => setSearchTerm(e.target.value)}
                                        placeholder="Type to search personalities..."
                                        className="search-input"
                                        autoFocus
                                    />
                                </div>
                                <div className="personality-list">
                                    {searchTerm.trim() === '' ? (
                                        <div className="no-results">Start typing to search personalities...</div>
                                    ) : filteredPersonalities.length > 0 ? (
                                        <ul>
                                            {filteredPersonalities.map(personality => (
                                                <li
                                                    key={personality}
                                                    onClick={() => handlePersonalitySelect(personality)}
                                                    className={personality.toLowerCase().startsWith(searchTerm.toLowerCase()) ? 'exact-match' : ''}
                                                >
                                                    {personality}
                                                </li>
                                            ))}
                                        </ul>
                                    ) : (
                                        <div className="no-results">No personalities found</div>
                                    )}
                                </div>
                            </div>
                        </div>
                    )}
                </div>

                <label className="checkbox-label">
                    <input
                        type="checkbox"
                        checked={form.isBot}
                        onChange={(e) => setForm({ ...form, isBot: e.target.checked })}
                        className="checkbox"
                    />
                    Is Bot
                </label>

                <button type="submit" className="submit-button">Sign Up</button>
                
                <p className="auth-link">
                    Already have an account? <span onClick={() => navigate('/login')}>Login</span>
                </p>
            </form>
        </div>
    );
};

export default Signup; 