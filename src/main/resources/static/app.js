
let me=null;

const $=id=>document.getElementById(id);

async function api(url,opt={}){
    let r=await fetch('/api'+url,{credentials:'same-origin',...opt}),d={};
    try{d=await r.json()}catch(e){}
    if(!r.ok)throw Error(d.error||'Request failed');
    return d;
}

function esc(s=''){
    return String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
}

function nice(s=''){
    return s.replaceAll('_',' ').toLowerCase().replace(/\b\w/g,c=>c.toUpperCase());
}

function badge(s){
    return `<span class="badge-status status-${s}">${nice(s)}</span>`;
}

function toast(s){
    $('toastText').textContent=s;
    bootstrap.Toast.getOrCreateInstance($('toast')).show();
}

function showPage(p){
    ['overview','tickets','create','detail'].forEach(x=>$(x+'Page').classList.toggle('d-none',x!==p));
    $('pageTitle').textContent=({overview:'Overview',tickets:'Tickets',create:'Create ticket',detail:'Ticket details'})[p];
    if(p==='tickets')loadTickets();
}

async function start(){
    try{
        me=await api('/auth/me');
        $('loginView').classList.add('d-none');
        $('appView').classList.remove('d-none');

        $('userName').textContent=me.fullName;
        $('userRole').textContent=nice(me.role);

        // Duplicate sidebar username removed.

        $('welcomeName').textContent=me.fullName.split(' ')[0];

        overview();
    }catch(e){}
}

$('loginForm').onsubmit=async e=>{
    e.preventDefault();
    try{
        me=await api('/auth/login',{
            method:'POST',
            headers:{'Content-Type':'application/json'},
            body:JSON.stringify({
                username:$('username').value,
                password:$('password').value
            })
        });
        start();
    }catch(x){
        $('loginError').textContent=x.message;
    }
};

$('logoutBtn').onclick=async()=>{
    await api('/auth/logout',{method:'POST'});
    location.reload();
};

async function overview(){
    try{
        let ts=await api('/tickets'),
        staff=['ADMIN','TEAM_LEAD','AGENT'].includes(me.role),
        d=staff?await api('/dashboard'):null,
        cards=staff?
        [['Total',d.total],['Pending',d.pending],['Overdue',d.overdue],['Resolved',d.resolved]]:
        [['My tickets',ts.length],['Active',ts.filter(t=>t.status!=='RESOLVED').length],['Resolved',ts.filter(t=>t.status==='RESOLVED').length]];

        $('stats').innerHTML=cards.map(c=>`
            <div class="col-6 col-xl-3">
                <div class="stat">
                    <div class="label">${c[0]}</div>
                    <div class="value">${c[1]}</div>
                </div>
            </div>`).join('');

        $('recentRows').innerHTML=ts.slice(0,5).map(t=>`
            <tr>
                <td><b>${t.ticketNumber}</b></td>
                <td>${esc(t.subject)}</td>
                <td>${badge(t.status)}</td>
                <td class="priority-${t.priority}">${nice(t.priority)}</td>
            </tr>`).join('')||'<tr><td colspan="4">No tickets yet.</td></tr>';

        $('workloadBox').innerHTML=staff?
            '<h5>Agent workload</h5>'+
            d.workload.map(w=>`
                <p class="d-flex justify-content-between">
                    <span>${esc(w.name)}</span>
                    <b>${w.count} active</b>
                </p>`).join('')
            :'';

    }catch(e){
        toast(e.message);
    }
}

async function loadTickets(){
    try{
        let p=new URLSearchParams();

        [['q','searchBox'],['status','statusFilter'],['priority','priorityFilter'],['category','categoryFilter']].forEach(([k,id])=>{
            if($(id).value)p.set(k,$(id).value);
        });

        let ts=await api('/tickets?'+p);

        $('ticketRows').innerHTML=ts.map(t=>`
            <tr>
                <td><b>${t.ticketNumber}</b></td>
                <td>${esc(t.subject)}</td>
                <td>${esc(t.category)}</td>
                <td class="priority-${t.priority}">${nice(t.priority)}</td>
                <td>${badge(t.status)}</td>
<td>
    <button class="btn btn-sm btn-outline-primary"
        onclick="openTicket(${t.id})">View</button>

    ${String(t.status).trim().toUpperCase() === 'RESOLVED' &&
  ['ADMIN', 'TEAM_LEAD'].includes(String(me.role).trim().toUpperCase()) ? `
        <button class="btn btn-sm btn-danger ms-1"
            onclick="deleteTicket(${t.id})">
            Delete
        </button>
    ` : ''}
</td>
            </tr>`).join('')||'<tr><td colspan="6">No tickets found.</td></tr>';

    }catch(e){
        toast(e.message);
    }
}

$('ticketForm').onsubmit=async e=>{
    e.preventDefault();
    try{
        let t=await api('/tickets',{method:'POST',body:new FormData(e.target)});
        toast('Created '+t.ticketNumber);
        e.target.reset();
        openTicket(t.id);
    }catch(x){
        toast(x.message);
    }
};

async function openTicket(id){
    try{
        let t=await api('/tickets/'+id),
        staff=['ADMIN','TEAM_LEAD','AGENT'].includes(me.role),
        us=staff?await api('/users'):[];

        showPage('detail');

        $('detailContent').innerHTML=`
        <div class="panel mb-3">
            <div class="d-flex justify-content-between">
                <div>
                    <small>${t.ticketNumber} · ${esc(t.category)}</small>
                    <h3 class="fw-bold">${esc(t.subject)}</h3>
                    <small>Submitted by ${esc(t.requester.fullName)} · ${new Date(t.createdAt).toLocaleString()}</small>
                </div>
                ${badge(t.status)}
            </div>
            <hr>
            <p>${esc(t.description)}</p>
            <p class="small">Priority: <b class="priority-${t.priority}">${nice(t.priority)}</b> · Assigned: ${esc(t.assignedTo?.fullName||'Unassigned')}</p>
            ${t.attachments.map(a=>`<a href="/api/attachments/${a.id}" target="_blank">${esc(a.name)}</a>`).join(' ')}
            ${staff?`
            <hr>
            <div class="row g-2">
                <div class="col-md-4">
                    <label>Status</label>
                    <select id="newStatus" class="form-select">
                        ${['OPEN','ASSIGNED','IN_PROGRESS','WAITING_FOR_REQUESTER','RESOLVED'].map(s=>`<option ${s===t.status?'selected':''}>${s}</option>`).join('')}
                    </select>
                </div>
                <div class="col-md-3">
                    <label>Priority</label>
                    <select id="newPriority" class="form-select">
                        ${['LOW','MEDIUM','HIGH','URGENT'].map(s=>`<option ${s===t.priority?'selected':''}>${s}</option>`).join('')}
                    </select>
                </div>
                <div class="col-md-3">
                    <label>Assign to</label>
                    <select id="newAssignee" class="form-select">
                        <option value="">No change</option>
                        ${us.filter(x=>['AGENT','TEAM_LEAD','ADMIN'].includes(x.role)).map(x=>`<option value="${x.id}" ${t.assignedTo?.id===x.id?'selected':''}>${esc(x.fullName)}</option>`).join('')}
                    </select>
                </div>
                <div class="col-md-2 d-flex align-items-end">
                    <button class="btn btn-primary w-100" onclick="saveTicket(${id})">Save</button>
                </div>
            </div>`:''}
        </div>

        <div class="row g-3">
            <div class="col-lg-8">
                <div class="panel">
                    <h5>Conversation</h5>
                    ${t.messages.map(m=>`
                        <div class="message ${m.author.id===me.id?'mine':''}">
                            <b>${esc(m.author.fullName)}</b>
                            <small class="float-end">${new Date(m.createdAt).toLocaleString()}</small>
                            <p class="mb-0 mt-2">${esc(m.body)}</p>
                        </div>`).join('')||'<p class="muted">No messages yet.</p>'}

                    <form id="msgForm">
                        <textarea id="msgBody" class="form-control my-2" rows="3" required placeholder="Write a comment or update"></textarea>
                        <button class="btn btn-primary btn-sm">Send message</button>
                    </form>
                </div>
            </div>

            <div class="col-lg-4">
                <div class="panel">
                    <h5>Activity history</h5>
                    ${t.history.map(h=>`
                        <div class="timeline">
                            <b>${nice(h.action)}</b>
                            <div>${esc(h.details)}</div>
                            <small class="muted">${esc(h.actor)} · ${new Date(h.createdAt).toLocaleString()}</small>
                        </div>`).join('')}
                </div>
            </div>
        </div>`;

        $('msgForm').onsubmit=async e=>{
            e.preventDefault();
            await api(`/tickets/${id}/messages`,{
                method:'POST',
                headers:{'Content-Type':'application/json'},
                body:JSON.stringify({body:$('msgBody').value})
            });
            openTicket(id);
        };

    }catch(e){
        toast(e.message);
    }
}

async function saveTicket(id){
    let b={
        status:$('newStatus').value,
        priority:$('newPriority').value
    };

    if($('newAssignee').value)b.assignedTo=$('newAssignee').value;

    try{
        await api('/tickets/'+id,{
            method:'PATCH',
            headers:{'Content-Type':'application/json'},
            body:JSON.stringify(b)
        });
        toast('Ticket updated');
        openTicket(id);
    }catch(e){
        toast(e.message);
    }
}

async function deleteTicket(id) {

    if (!confirm('Are you sure you want to permanently delete this resolved ticket?')) {
        return;
    }

    try {
        await api('/tickets/' + id, {
            method: 'DELETE'
        });

        toast('Ticket deleted successfully');

        await loadTickets();
        await overview();

    } catch (e) {
        toast(e.message);
    }
}

start();
