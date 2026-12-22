package com.futboltv.espn.server

object WebDashboardHtml {

    fun getDashboardHtml(): String {
        val d = "$"
        return """
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>ESPN Futbol TV - Remote Management</title>
    <style>
        :root {
            --bg-color: #121212;
            --card-bg: #1e1e24;
            --primary: #e50914;
            --primary-hover: #b20710;
            --text-color: #ffffff;
            --text-secondary: #a0a0a0;
            --border-color: #2c2c34;
            --accent: #2196f3;
            --success: #4caf50;
        }
        * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; }
        body { background-color: var(--bg-color); color: var(--text-color); padding: 20px; line-height: 1.5; }
        header { display: flex; justify-content: space-between; align-items: center; background: var(--card-bg); padding: 20px; border-radius: 12px; border: 1px solid var(--border-color); margin-bottom: 20px; flex-wrap: wrap; gap: 10px; }
        .logo-title { display: flex; align-items: center; gap: 12px; }
        .logo-title h1 { font-size: 1.5rem; color: var(--primary); font-weight: 800; text-transform: uppercase; letter-spacing: 1px; }
        .status-badge { background: #263238; color: #80deea; padding: 6px 14px; border-radius: 20px; font-size: 0.9rem; border: 1px solid #37474f; }
        
        .nav-tabs { display: flex; gap: 10px; margin-bottom: 20px; border-bottom: 1px solid var(--border-color); padding-bottom: 10px; flex-wrap: wrap; }
        .tab-btn { background: var(--card-bg); color: var(--text-secondary); border: 1px solid var(--border-color); padding: 10px 20px; border-radius: 8px; cursor: pointer; font-size: 0.95rem; font-weight: 600; transition: all 0.2s; }
        .tab-btn.active, .tab-btn:hover { background: var(--primary); color: #fff; border-color: var(--primary); }
        
        .tab-content { display: none; }
        .tab-content.active { display: block; }
        
        .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 20px; margin-bottom: 20px; }
        .card { background: var(--card-bg); border: 1px solid var(--border-color); border-radius: 12px; padding: 20px; }
        .card h2 { font-size: 1.2rem; margin-bottom: 15px; color: var(--text-color); border-bottom: 2px solid var(--primary); padding-bottom: 6px; }
        
        .form-group { margin-bottom: 15px; }
        .form-group label { display: block; margin-bottom: 6px; font-size: 0.85rem; color: var(--text-secondary); font-weight: 600; }
        .form-group input, .form-group select, .form-group textarea { width: 100%; padding: 10px 12px; background: #121216; border: 1px solid var(--border-color); border-radius: 6px; color: #fff; font-size: 0.9rem; }
        .form-group input:focus, .form-group select:focus, .form-group textarea:focus { border-color: var(--accent); outline: none; }
        
        .btn { background: var(--primary); color: white; border: none; padding: 10px 18px; border-radius: 6px; font-weight: 600; cursor: pointer; transition: background 0.2s; font-size: 0.9rem; }
        .btn:hover { background: var(--primary-hover); }
        .btn-secondary { background: #37474f; }
        .btn-secondary:hover { background: #455a64; }
        .btn-danger { background: #d32f2f; }
        .btn-danger:hover { background: #9a0007; }
        .btn-success { background: var(--success); }
        .btn-success:hover { background: #388e3c; }
        
        table { width: 100%; border-collapse: collapse; margin-top: 10px; }
        th, td { text-align: left; padding: 12px; border-bottom: 1px solid var(--border-color); font-size: 0.9rem; }
        th { background: #18181c; color: var(--text-secondary); font-weight: 600; }
        tr:hover { background: #252530; }
        
        .channel-logo { width: 36px; height: 36px; object-fit: contain; border-radius: 4px; background: #000; padding: 2px; }
        .search-bar { display: flex; gap: 10px; margin-bottom: 15px; flex-wrap: wrap; }
        .search-bar input { flex: 1; min-width: 200px; }
        
        .badge { padding: 4px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: bold; }
        .badge-live { background: #d32f2f; color: white; }
        .badge-upcoming { background: #0288d1; color: white; }
        .badge-fav { color: #ffd700; font-size: 1.2rem; cursor: pointer; }

        .notification { position: fixed; bottom: 20px; right: 20px; padding: 14px 20px; border-radius: 8px; color: white; background: #323232; box-shadow: 0 4px 12px rgba(0,0,0,0.5); display: none; z-index: 1000; }
    </style>
</head>
<body>

    <header>
        <div class="logo-title">
            <h1>⚽ ESPN Futbol TV</h1>
            <span class="status-badge" id="server-status">Connecting...</span>
        </div>
        <div id="quick-stats" style="font-size: 0.9rem; color: var(--text-secondary);">
            Playlists: <b id="stat-playlists" style="color: #fff;">0</b> | 
            Channels: <b id="stat-channels" style="color: #fff;">0</b>
        </div>
    </header>

    <div class="nav-tabs">
        <button class="tab-btn active" onclick="switchTab('playlists-tab')">📋 Playlists & Sources</button>
        <button class="tab-btn" onclick="switchTab('channels-tab')">📺 Channel Manager</button>
        <button class="tab-btn" onclick="switchTab('matches-tab')">🏆 Football Matches</button>
        <button class="tab-btn" onclick="switchTab('settings-tab')">⚙️ Server Settings</button>
    </div>

    <!-- TAB 1: PLAYLISTS & SOURCES -->
    <div id="playlists-tab" class="tab-content active">
        <div class="grid">
            <!-- Add M3U -->
            <div class="card">
                <h2>Add M3U Playlist</h2>
                <form id="form-m3u" onsubmit="submitM3u(event)">
                    <div class="form-group">
                        <label>Playlist Name</label>
                        <input type="text" id="m3u-name" placeholder="e.g. Sports M3U" required>
                    </div>
                    <div class="form-group">
                        <label>M3U / M3U8 URL</label>
                        <input type="url" id="m3u-url" placeholder="http://example.com/playlist.m3u">
                    </div>
                    <div class="form-group">
                        <label>Or Paste Raw M3U Content</label>
                        <textarea id="m3u-content" rows="4" placeholder="#EXTM3U&#10;#EXTINF:-1,ESPN HD&#10;http://..."></textarea>
                    </div>
                    <button type="submit" class="btn">Add M3U Playlist</button>
                </form>
            </div>

            <!-- Add Xtream -->
            <div class="card">
                <h2>Add Xtream Codes API</h2>
                <form id="form-xtream" onsubmit="submitXtream(event)">
                    <div class="form-group">
                        <label>Account Name</label>
                        <input type="text" id="xtream-name" placeholder="e.g. Xtream VIP" required>
                    </div>
                    <div class="form-group">
                        <label>Server URL / Host</label>
                        <input type="text" id="xtream-url" placeholder="http://xtream-server.com:8080" required>
                    </div>
                    <div class="form-group">
                        <label>Username</label>
                        <input type="text" id="xtream-user" required>
                    </div>
                    <div class="form-group">
                        <label>Password</label>
                        <input type="password" id="xtream-pass" required>
                    </div>
                    <button type="submit" class="btn btn-success">Add Xtream Account</button>
                </form>
            </div>

            <!-- Custom Plugin / Server -->
            <div class="card">
                <h2>Custom Plugin / Server Link</h2>
                <form id="form-custom-server" onsubmit="submitCustomServer(event)">
                    <div class="form-group">
                        <label>Server Name</label>
                        <input type="text" id="custom-name" placeholder="e.g. External Plugin Stream" required>
                    </div>
                    <div class="form-group">
                        <label>Custom Stream Server URL</label>
                        <input type="url" id="custom-url" placeholder="http://192.168.1.50:9000/playlist.m3u" required>
                    </div>
                    <button type="submit" class="btn btn-secondary">Add Custom Server</button>
                </form>
            </div>
        </div>

        <!-- Existing Playlists Table -->
        <div class="card">
            <h2>Active Playlists</h2>
            <table>
                <thead>
                    <tr>
                        <th>Name</th>
                        <th>Type</th>
                        <th>URL / Host</th>
                        <th>Channels</th>
                        <th>Last Updated</th>
                        <th>Actions</th>
                    </tr>
                </thead>
                <tbody id="playlists-table-body">
                    <tr><td colspan="6" style="text-align:center;">Loading playlists...</td></tr>
                </tbody>
            </table>
        </div>
    </div>

    <!-- TAB 2: CHANNEL MANAGER -->
    <div id="channels-tab" class="tab-content">
        <div class="card">
            <h2>Channel Management</h2>
            <div class="search-bar">
                <input type="text" id="channel-search" placeholder="Search channel name or group..." oninput="loadChannels()">
                <select id="channel-group-filter" onchange="loadChannels()">
                    <option value="">All Groups</option>
                </select>
                <label style="display:flex; align-items:center; gap:6px; cursor:pointer;">
                    <input type="checkbox" id="fav-only-filter" onchange="loadChannels()"> Favorites Only
                </label>
            </div>
            <table>
                <thead>
                    <tr>
                        <th>Logo</th>
                        <th>Name</th>
                        <th>Group</th>
                        <th>Fav</th>
                        <th>Stream URL</th>
                        <th>Action</th>
                    </tr>
                </thead>
                <tbody id="channels-table-body">
                    <tr><td colspan="6" style="text-align:center;">Loading channels...</td></tr>
                </tbody>
            </table>
        </div>
    </div>

    <!-- TAB 3: FOOTBALL MATCHES -->
    <div id="matches-tab" class="tab-content">
        <div class="grid">
            <div class="card">
                <h2>Add / Edit Football Match</h2>
                <form id="form-match" onsubmit="submitMatch(event)">
                    <div class="form-group">
                        <label>Home Team</label>
                        <input type="text" id="match-home" placeholder="Real Madrid" required>
                    </div>
                    <div class="form-group">
                        <label>Away Team</label>
                        <input type="text" id="match-away" placeholder="Barcelona" required>
                    </div>
                    <div class="form-group">
                        <label>League / Tournament</label>
                        <input type="text" id="match-league" value="La Liga" required>
                    </div>
                    <div class="form-group">
                        <label>Status</label>
                        <select id="match-status">
                            <option value="LIVE">LIVE</option>
                            <option value="UPCOMING" selected>UPCOMING</option>
                            <option value="FINISHED">FINISHED</option>
                        </select>
                    </div>
                    <div class="form-group">
                        <label>Stream URL (m3u8 / ts)</label>
                        <input type="url" id="match-stream" placeholder="http://stream.url/live.m3u8">
                    </div>
                    <button type="submit" class="btn btn-success">Save Football Match</button>
                </form>
            </div>

            <div class="card" style="grid-column: span 2;">
                <h2>Football Matches Schedule & Live Streams</h2>
                <table>
                    <thead>
                        <tr>
                            <th>Teams</th>
                            <th>League</th>
                            <th>Status</th>
                            <th>Streams</th>
                            <th>Action</th>
                        </tr>
                    </thead>
                    <tbody id="matches-table-body">
                        <tr><td colspan="5" style="text-align:center;">Loading matches...</td></tr>
                    </tbody>
                </table>
            </div>
        </div>
    </div>

    <!-- TAB 4: SERVER SETTINGS -->
    <div id="settings-tab" class="tab-content">
        <div class="grid">
            <div class="card">
                <h2>Remote Web Server Configuration</h2>
                <div class="form-group">
                    <label>Current Local IP & Port</label>
                    <input type="text" id="server-ip-display" readonly style="background:#222; color:#00e676; font-weight:bold;">
                </div>
                <div class="form-group">
                    <label>Web Server Port</label>
                    <input type="number" id="server-port-input" value="8080" required>
                </div>
                <button class="btn" onclick="saveServerPort()">Save Port</button>
            </div>

            <div class="card">
                <h2>Registered Custom Stream / Plugin Servers</h2>
                <div id="custom-servers-list">Loading custom servers...</div>
            </div>
        </div>
    </div>

    <div id="toast" class="notification"></div>

    <script>
        function switchTab(tabId) {
            document.querySelectorAll('.tab-content').forEach(el => el.classList.remove('active'));
            document.querySelectorAll('.tab-btn').forEach(el => el.classList.remove('active'));
            document.getElementById(tabId).classList.add('active');
            event.target.classList.add('active');
            if (tabId === 'channels-tab') loadChannels();
            if (tabId === 'matches-tab') loadMatches();
            if (tabId === 'settings-tab') loadSettings();
        }

        function showNotification(msg, isError = false) {
            const toast = document.getElementById('toast');
            toast.innerText = msg;
            toast.style.background = isError ? '#d32f2f' : '#388e3c';
            toast.style.display = 'block';
            setTimeout(() => { toast.style.display = 'none'; }, 3500);
        }

        async function loadStatus() {
            try {
                const res = await fetch('/api/status');
                const data = await res.json();
                document.getElementById('server-status').innerText = `Online: ${d}{data.localIp}:${d}{data.port}`;
                document.getElementById('stat-playlists').innerText = data.playlistCount || 0;
                document.getElementById('stat-channels').innerText = data.channelCount || 0;
                document.getElementById('server-ip-display').value = `http://${d}{data.localIp}:${d}{data.port}`;
            } catch (e) {
                document.getElementById('server-status').innerText = 'Offline / Error';
            }
        }

        async function loadPlaylists() {
            try {
                const res = await fetch('/api/playlists');
                const playlists = await res.json();
                const tbody = document.getElementById('playlists-table-body');
                if (playlists.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;">No playlists added yet.</td></tr>';
                    return;
                }
                tbody.innerHTML = playlists.map(p => `
                    <tr>
                        <td><b>${d}{p.name}</b></td>
                        <td><span class="badge" style="background:#37474f;">${d}{p.type}</span></td>
                        <td style="word-break:break-all; max-width:250px;">${d}{p.url || p.xtreamServerUrl || 'Raw Content'}</td>
                        <td>${d}{p.channelCount}</td>
                        <td>${d}{new Date(p.lastUpdated).toLocaleString()}</td>
                        <td>
                            <button class="btn btn-secondary" onclick="syncPlaylist('${d}{p.id}')">🔄 Sync</button>
                            <button class="btn btn-danger" onclick="deletePlaylist('${d}{p.id}')">🗑️ Delete</button>
                        </td>
                    </tr>
                `).join('');
            } catch (e) {
                console.error(e);
            }
        }

        async function submitM3u(e) {
            e.preventDefault();
            const name = document.getElementById('m3u-name').value;
            const url = document.getElementById('m3u-url').value;
            const content = document.getElementById('m3u-content').value;
            
            const res = await fetch('/api/playlists', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ name, type: 'M3U', url, rawContent: content })
            });
            if (res.ok) {
                showNotification('M3U Playlist Added & Synced!');
                document.getElementById('form-m3u').reset();
                loadPlaylists();
                loadStatus();
            } else {
                showNotification('Failed to add M3U playlist', true);
            }
        }

        async function submitXtream(e) {
            e.preventDefault();
            const name = document.getElementById('xtream-name').value;
            const url = document.getElementById('xtream-url').value;
            const username = document.getElementById('xtream-user').value;
            const password = document.getElementById('xtream-pass').value;

            const res = await fetch('/api/playlists', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ name, type: 'XTREAM', xtreamServerUrl: url, xtreamUsername: username, xtreamPassword: password })
            });
            if (res.ok) {
                showNotification('Xtream Account Added & Synced!');
                document.getElementById('form-xtream').reset();
                loadPlaylists();
                loadStatus();
            } else {
                showNotification('Failed to add Xtream account', true);
            }
        }

        async function submitCustomServer(e) {
            e.preventDefault();
            const name = document.getElementById('custom-name').value;
            const url = document.getElementById('custom-url').value;

            const res = await fetch('/api/playlists', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ name, type: 'CUSTOM_SERVER', url })
            });
            if (res.ok) {
                showNotification('Custom Server Added!');
                document.getElementById('form-custom-server').reset();
                loadPlaylists();
                loadStatus();
            } else {
                showNotification('Failed to add custom server', true);
            }
        }

        async function syncPlaylist(id) {
            showNotification('Syncing playlist channels...');
            const res = await fetch(`/api/playlists/${d}{id}/sync`, { method: 'POST' });
            if (res.ok) {
                showNotification('Playlist synced successfully!');
                loadPlaylists();
                loadStatus();
            } else {
                showNotification('Sync failed', true);
            }
        }

        async function deletePlaylist(id) {
            if (!confirm('Are you sure you want to delete this playlist?')) return;
            const res = await fetch(`/api/playlists/${d}{id}`, { method: 'DELETE' });
            if (res.ok) {
                showNotification('Playlist deleted');
                loadPlaylists();
                loadStatus();
            }
        }

        async function loadChannels() {
            const query = document.getElementById('channel-search').value;
            const group = document.getElementById('channel-group-filter').value;
            const favOnly = document.getElementById('fav-only-filter').checked;

            const url = `/api/channels?search=${d}{encodeURIComponent(query)}&group=${d}{encodeURIComponent(group)}&favoriteOnly=${d}{favOnly}`;
            const res = await fetch(url);
            const channels = await res.json();
            
            const tbody = document.getElementById('channels-table-body');
            if (channels.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;">No channels found.</td></tr>';
                return;
            }
            tbody.innerHTML = channels.map(c => `
                <tr>
                    <td><img src="${d}{c.logoUrl || ''}" class="channel-logo" onerror="this.src='https://via.placeholder.com/36?text=TV'"></td>
                    <td><b>${d}{c.name}</b></td>
                    <td><span class="badge" style="background:#263238;">${d}{c.groupTitle || 'General'}</span></td>
                    <td>
                        <span class="badge-fav" onclick="toggleFav('${d}{c.id}', ${d}{!c.isFavorite})">
                            ${d}{c.isFavorite ? '★' : '☆'}
                        </span>
                    </td>
                    <td style="word-break:break-all; font-size:0.8rem; max-width:300px;">${d}{c.streamUrl}</td>
                    <td>
                        <button class="btn btn-danger" onclick="deleteChannel('${d}{c.id}')">Delete</button>
                    </td>
                </tr>
            `).join('');
        }

        async function toggleFav(channelId, isFavorite) {
            await fetch('/api/channels/favorite', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ channelId, isFavorite })
            });
            loadChannels();
        }

        async function deleteChannel(channelId) {
            await fetch(`/api/channels/${d}{channelId}`, { method: 'DELETE' });
            loadChannels();
        }

        async function loadMatches() {
            const res = await fetch('/api/matches');
            const matches = await res.json();
            const tbody = document.getElementById('matches-table-body');
            if (matches.length === 0) {
                tbody.innerHTML = '<tr><td colspan="5" style="text-align:center;">No football matches listed.</td></tr>';
                return;
            }
            tbody.innerHTML = matches.map(m => `
                <tr>
                    <td><b>${d}{m.homeTeam} vs ${d}{m.awayTeam}</b></td>
                    <td>${d}{m.league}</td>
                    <td><span class="badge ${d}{m.status === 'LIVE' ? 'badge-live' : 'badge-upcoming'}">${d}{m.status}</span></td>
                    <td style="word-break:break-all; font-size:0.8rem;">${d}{(m.streamUrls || []).join('<br>')}</td>
                    <td>
                        <button class="btn btn-danger" onclick="deleteMatch('${d}{m.id}')">Delete</button>
                    </td>
                </tr>
            `).join('');
        }

        async function submitMatch(e) {
            e.preventDefault();
            const homeTeam = document.getElementById('match-home').value;
            const awayTeam = document.getElementById('match-away').value;
            const league = document.getElementById('match-league').value;
            const status = document.getElementById('match-status').value;
            const streamUrl = document.getElementById('match-stream').value;

            const res = await fetch('/api/matches', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    id: Date.now().toString(),
                    homeTeam,
                    awayTeam,
                    league,
                    status,
                    matchTimeMillis: Date.now(),
                    streamUrls: streamUrl ? [streamUrl] : []
                })
            });
            if (res.ok) {
                showNotification('Match saved!');
                document.getElementById('form-match').reset();
                loadMatches();
            }
        }

        async function deleteMatch(id) {
            await fetch(`/api/matches/${d}{id}`, { method: 'DELETE' });
            loadMatches();
        }

        async function loadSettings() {
            const res = await fetch('/api/configs');
            const config = await res.json();
            document.getElementById('server-port-input').value = config.port || 8080;
            const serversDiv = document.getElementById('custom-servers-list');
            const list = config.customPluginUrls || [];
            if (list.length === 0) {
                serversDiv.innerHTML = '<p style="color:var(--text-secondary);">No custom server URLs registered.</p>';
            } else {
                serversDiv.innerHTML = '<ul>' + list.map(u => `<li>${d}{u} <button class="btn btn-danger" onclick="removeCustomServer('${d}{u}')" style="padding:2px 8px; font-size:0.75rem;">Remove</button></li>`).join('') + '</ul>';
            }
        }

        // Init
        loadStatus();
        loadPlaylists();
    </script>
</body>
</html>
        """.trimIndent()
    }
}
