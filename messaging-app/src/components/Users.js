import React, { useState, useEffect } from 'react';
import axios from 'axios';
import './Users.css';

const Users = () => {
    const [users, setUsers] = useState([]);
    const [form, setForm] = useState({ username: '',password:'', email: '',phonenumber: '' ,isBot: false, personality: '' });

    const handleSubmit = (e) => {
        e.preventDefault();
        axios.post('http://localhost:8080/users', form)
            .then(response => setUsers([...users, response.data]))
            .catch(error => console.error('There was an error!', error));
    };

    // useEffect(() => {
    //     axios.get('http://localhost:8080/users')
    //         .then(response => setUsers(response.data))
    //         .catch(error => console.error('There was an error!', error));
    // }, []);


    const handleDelete = (id) => {
        axios.delete(`http://localhost:8080/users/${id}`)
            .then(() => setUsers(users.filter(user => user.id !== id)))
            .catch(error => console.error('There was an error!', error));
    };

    return (
        <div className="users-container">
            <h2>Users</h2>
            <ul className="users-list">
                {users.map(user => (
                    <li key={user.id} className="user-item">
                        {user.username} ({user.isBot ? 'Bot' : 'Human'}) - {user.personality}
                        <button onClick={() => handleDelete(user.id)} className="delete-button">Delete</button>
                    </li>
                ))}
            </ul>
            <form onSubmit={handleSubmit} className="user-form">
                <input
                    type="text"
                    value={form.username}
                    onChange={(e) => setForm({ ...form, username: e.target.value })}
                    placeholder="Username"
                    className="input-field"
                />
                    <input
                    type="text"
                    value={form.password}
                    onChange={(e) => setForm({ ...form, password: e.target.value })}
                    placeholder="Password"
                    className="input-field"
                />
                <input
                    type="text"
                    value={form.email}
                    onChange={(e) => setForm({ ...form, email: e.target.value })}
                    placeholder="Email"
                    className="input-field"
                />
                                <input
                    type="text"
                    value={form.phonenumber}
                    onChange={(e) => setForm({ ...form, phonenumber: e.target.value })}
                    placeholder="Phone Number"
                    className="input-field"
                />
                <input
                    type="text"
                    value={form.personality}
                    onChange={(e) => setForm({ ...form, personality: e.target.value })}
                    placeholder="Personality"
                    className="input-field"
                />
                <label className="checkbox-label">
                    Is Bot:
                    <input
                        type="checkbox"
                        checked={form.isBot}
                        onChange={(e) => setForm({ ...form, isBot: e.target.checked })}
                        className="checkbox"
                    />
                </label>
                <button type="submit" className="submit-button">Add User</button>
            </form>
        </div>
    );
};

export default Users;
