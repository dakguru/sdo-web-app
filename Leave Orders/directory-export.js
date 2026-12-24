/* Staff-directory download card (Excel / PDF) — shared by the Employee
   Directory (/employees) and Office Management (/office-management) pages,
   included via <script src="/leave-orders/directory-export.js"></script>.

   Renders into <div id="dir-export"></div> using the host page's card styles.
   Data (staff, mobiles, office master) is fetched fresh at download time, so
   edits made on any page are always reflected.

   Every personal, service, office, identity and bank detail held for the
   official is exported; pay amounts (earnings / deductions) are not.
   Excel: one column per detail (see COLS) — columns with no data at all in the
   selection are dropped. PDF: the same details stacked into fewer columns so
   they fit A4 landscape (see PDF_COLS).
   Grouped sub-division-wise (Excel: one sheet each; PDF: one section each). */
(function(){
  const host=document.getElementById('dir-export');
  if(!host) return;
  const cln=v=>(v==null?'':String(v)).trim();
  const say=(m,err)=>{ if(typeof toast==='function') toast(m,err); else alert(m); };
  // Excel columns: [heading, row key, width, kind]. 'must' columns stay even when empty.
  const COLS=[
    ['Name of the Official','name',30,'must'],['Employee / Resource ID','id',14,'must'],['Staff Type','typeLabel',13,'must'],
    ['Designation','desig',24,'must'],['Name of their Office','officeName',28,'must'],['BO/SO','boso',7,'must'],
    ['Office ID','oid',11,'must'],['Account Office','acct',24,'must'],['Mobile Number','mobile',14,'must'],
    ['Date of Birth','dob',13,'date'],['Date of Joining','doj',14,'date'],['Gender','gender',9],['Level','level',8],
    ['Father / Guardian','father',26],['Community','community',11],['Education','education',16],
    ['Email','email',30],['Address','address',44],['PIN Code','pin',10],
    ['PAN','pan',13],['Aadhaar','aadhaar',15],
    ['Bank Account No.','bankAcc',19],['IFSC','ifsc',14],['Bank Type','bankType',10],
    ['Establishment','est',26],['Est. Key','estKey',12],['Post ID','postId',12],['Payroll ID','payrollId',12],['DDO Office ID','ddo',13],
    ['Status','status',13],['Date of Exit','exitDate',13,'date'],['Exit Reason','exitReason',22],['Remarks','remarks',28],
  ];
  const BOSO={BPO:'BO',SPO:'SO',SDO:'SO',HPO:'HO'};
  const UNMAPPED='(Not in office master)';

  // Staff-type sub-categories offered in the picker.
  const TYPES={
    BOTH:{label:'Both (Departmental + GDS)', match:t=>t==='DS'||t==='GDS'},
    DS:  {label:'Departmental',              match:t=>t==='DS'},
    GDS: {label:'GDS',                       match:t=>t==='GDS'},
    ALL: {label:'All (incl. Outsiders)',     match:()=>true},
  };
  host.className='card';
  host.innerHTML=
    '<h2><span class="num">&#8595;</span> Download staff directory</h2>'+
    '<div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center">'+
      '<select id="dx-sub" class="pick" style="max-width:300px;flex:0 1 300px"><option value="">All sub-divisions</option></select>'+
      '<select id="dx-type" class="pick" style="max-width:250px;flex:0 1 250px">'+
        Object.keys(TYPES).map(k=>'<option value="'+k+'">'+TYPES[k].label+'</option>').join('')+
      '</select>'+
      '<button class="btn" id="dx-xlsx">&#128202; Download Excel</button>'+
      '<button class="btn" id="dx-pdf">&#128196; Download PDF</button>'+
    '</div>'+
    '<div class="muted" style="font-size:12px;margin-top:8px">All details of each official: name, employee ID, designation, office, account office, mobile, date of birth, date of joining, gender, level, PAN, bank account, establishment and post IDs, status (plus father&rsquo;s name, address, Aadhaar etc. for outsiders) &mdash; sorted by Account Office, then office, then designation (BPM &middot; ABPM &middot; Dak Sevak); grouped sub-division-wise. Contains personal and bank details &mdash; share with care. Pay amounts are not included.</div>';
  const subSel=host.querySelector('#dx-sub'), typeSel=host.querySelector('#dx-type'), xlsBtn=host.querySelector('#dx-xlsx'), pdfBtn=host.querySelector('#dx-pdf');

  // ---- Data sources: Supabase first (the app's real store), /api/* only as a
  // guarded fallback. The /api/* endpoints are NOT deployed as functions, so
  // fetching them blindly returns Vercel's 404 HTML page and r.json() throws
  // ("Unexpected token 'T', \"The page c\"..."). Mirror the Employee Directory's
  // own loader so downloads always reflect the live cloud data.
  const sbReady=async()=>{ try{ if(typeof SB==='undefined') return false; await SB.init(); return !!SB.ready; }catch(e){ return false; } };
  async function fetchJson(url){ const r=await fetch(url,{cache:'no-store'}); if(!r.ok) throw new Error(url+' '+r.status); return r.json(); }

  // Office master: Supabase OFFICES → /api/offices-master → /data/office_master.json
  async function loadOffices(){
    if(await sbReady()){ try{ const ds=await SB.getDataset('OFFICES'); if(ds&&ds.data&&ds.data.length) return ds.data; }catch(e){} }
    for(const u of ['/api/offices-master','/data/office_master.json']){
      try{ const j=await fetchJson(u); const offs=j.offices||j||[]; if(offs.length) return offs; }catch(e){}
    }
    return [];
  }
  // Staff: Supabase DS + GDS + OUT datasets → /api/employees
  async function loadEmployees(){
    if(await sbReady()){
      try{
        const [ds,gs,out]=await Promise.all([SB.getDataset('DS'),SB.getDataset('GDS'),SB.getDataset('OUT')]);
        if(ds||gs||out) return [].concat((ds&&ds.data)||[],(gs&&gs.data)||[],(out&&out.data)||[]);
      }catch(e){}
    }
    try{ const d=await fetchJson('/api/employees'); return Array.isArray(d.employees)?d.employees:[]; }catch(e){ return []; }
  }
  // Mobile numbers: Supabase TEL + individual phone edits → /api/mobiles. Phone
  // edits also overlay outsiders' own mobile_no, matching the directory display.
  async function loadMobiles(emps){
    if(await sbReady()){
      try{
        const tel=await SB.getDataset('TEL');
        const map=Object.assign({},(tel&&tel.data)||{});
        const edits=await SB.getPhoneEdits();
        for(const ed of (edits||[])){
          const id=cln(ed.target_id);
          if(ed.target_type==='OUTSIDER'){ const o=(emps||[]).find(e=>e._type==='OUT'&&cln(e.resource_id)===id); if(o) o.mobile_no=ed.phone; }
          else if(ed.target_type==='EMPLOYEE'){ if(ed.phone) map[id]=ed.phone; else delete map[id]; }
        }
        return map;
      }catch(e){}
    }
    try{ const m=await fetchJson('/api/mobiles'); return (m&&m.map)||{}; }catch(e){ return {}; }
  }

  // Populate the sub-division picker from the office master (best effort). Deferred
  // to a macrotask so supabase-sync.js (loaded just after this script) has defined SB.
  setTimeout(async()=>{
    try{
      const offsAll=await loadOffices();
      const offs=window.KarurScope?KarurScope.filterOffices(offsAll):offsAll;
      const subs=new Set();
      for(const o of offs) subs.add(cln(o.sub_division)||'(Head / Admin)');
      for(const s of [...subs].sort((a,b)=>a.localeCompare(b))){
        const opt=document.createElement('option'); opt.value=s; opt.textContent=s; subSel.append(opt);
      }
    }catch(e){}
  },0);

  // yyyy-mm-dd → dd-mm-yyyy; anything else unchanged.
  const dmy=v=>{ const t=cln(v), m=t.match(/^(\d{4})-(\d{2})-(\d{2})/); return m? m[3]+'-'+m[2]+'-'+m[1] : t; };
  // dd-mm-yyyy → a real Excel date cell (sortable / filterable); other text stays as text.
  const dateCell=v=>{
    const m=v.match(/^(\d{2})-(\d{2})-(\d{4})$/); if(!m) return v;
    const serial=Date.UTC(+m[3],+m[2]-1,+m[1])/86400000+25569;
    return serial>60? {t:'n',v:serial,z:'dd-mm-yyyy'} : v;
  };

  /* ---------- data assembly (always fetched fresh) ---------- */
  async function buildRows(){
    if(window.KarurScope){ try{ await KarurScope.load(); }catch(e){} }
    const [rawEmps,offsAll]=await Promise.all([loadEmployees(),loadOffices()]);
    const mobiles=await loadMobiles(rawEmps);
    // Only Karur Sub Division staff and offices are exported.
    const emps=rawEmps.filter(e=>window.KarurScope?KarurScope.inScope(e):true);
    const masterOffs=window.KarurScope?KarurScope.filterOffices(offsAll):offsAll;
    const master=new Map(masterOffs.map(o=>[cln(o.office_id),o]));
    const rows=[];
    for(const e of emps){
      const isOut=e._type==='OUT';
      const name=isOut? [e.first_name,e.middle_name,e.last_name].map(cln).filter(Boolean).join(' ') : cln(e.Employee_name);
      if(!name) continue;
      const oid=cln(isOut? e.office_id : e.Office_id);
      const m=master.get(oid);
      rows.push({
        type: e._type||'DS',
        sub: m? (cln(m.sub_division)||'(Head / Admin)') : UNMAPPED,
        officeName: m? cln(m.office_name) : (isOut? cln(e.office_name) : cln(e.Office_desc)),
        boso: m? (BOSO[cln(m.office_type)]||cln(m.office_type)) : '',
        oid,
        // A BO's accounts are kept at its Sub Office; SOs (and the HO) account to the Head Office.
        acct: m? (cln(m.office_type)==='BPO' ? (cln(m.so_name)||cln(m.ho_name)) : (cln(m.ho_name)||cln(m.office_name))) : '',
        name,
        desig: isOut? (cln(e.post_desc)||'Outsider') : cln(e.Post_desc),
        mobile: isOut? cln(e.mobile_no) : cln(mobiles[cln(e.Employee_id)]),
        typeLabel: isOut?'Outsider':(e._type==='GDS'?'GDS':'Departmental'),
        id: cln(isOut? e.resource_id : e.Employee_id),
        dob: dmy(isOut? e.date_of_birth : e.Date_of_birth),
        doj: isOut? '' : dmy(cln(e.Date_of_join)||e._joinedDeptDate),
        gender: cln(isOut? e.gender : e.Gender),
        level: cln(e.Level),
        father: cln(e.father_name),
        community: cln(e.community),
        education: cln(e.education_qualification),
        email: cln(e.personal_email_id),
        address: [e.address1,e.address2,e.address3,e.address4].map(cln).filter(Boolean).join(', '),
        pin: cln(e.pin_code),
        pan: cln(isOut? e.pan_number : e.Pancard_number),
        aadhaar: cln(e.aadhaar_number),
        bankAcc: cln(isOut? e.bank_acc_no : e.Bank_acc_no),
        ifsc: cln(isOut? e.ifsc_code : e.IFSC_code),
        bankType: cln(isOut? e.bank_type : e.Bank_type),
        est: cln(e.Est_description), estKey: cln(e.Est_key), postId: cln(e.Post_id),
        payrollId: cln(e.Payroll_id), ddo: cln(e.DDO_Office_ID),
        // Directory status, as shown on the page (not the payroll bill's "Approved" / "Paid").
        status: isOut? cln(e.resource_status) : (cln(e._status)||'Active'),
        exitDate: dmy(e._exitDate), exitReason: cln(e._exitReason),
        remarks: cln(isOut? e.remarks : (e._exitRemarks||e._addRemarks)),
      });
    }
    return rows;
  }
  // Designation precedence inside an office: BPM, then ABPM, then Dak Sevak,
  // then everything else (alphabetical). Handles both the abbreviations and
  // the spelled-out payroll designations.
  function desigRank(d){
    const s=cln(d).toUpperCase();
    if(s==='ABPM'||s.includes('ASSISTANT')) return 2;      // before the BPM check: "Assistant Branch Post Master" contains "Branch Post"
    if(s==='BPM'||s.includes('BRANCH POST')) return 1;
    if(s==='DS'||s.includes('DAK SEVAK')) return 3;
    return 4;
  }
  // -> [ [subName, rows-sorted-acct-office → office → designation → name], ... ] (parenthesised groups last)
  function groupRows(rows, subFilter, typeKey){
    const match=(TYPES[typeKey]||TYPES.BOTH).match;
    const list=rows.filter(r=>match(r.type) && (!subFilter || r.sub===subFilter));
    const m=new Map();
    for(const r of list){ if(!m.has(r.sub)) m.set(r.sub,[]); m.get(r.sub).push(r); }
    const keys=[...m.keys()].sort((a,b)=>{
      const pa=a.startsWith('('), pb=b.startsWith('(');
      if(pa!==pb) return pa?1:-1;
      return a.localeCompare(b);
    });
    return keys.map(k=>[k, m.get(k).sort((x,y)=>
      x.acct.localeCompare(y.acct) ||
      x.officeName.localeCompare(y.officeName) ||
      (desigRank(x.desig)-desigRank(y.desig)) ||
      x.desig.localeCompare(y.desig) ||
      x.name.localeCompare(y.name))]);
  }
  const today=()=>{ const d=new Date(),p=n=>String(n).padStart(2,'0'); return d.getFullYear()+'-'+p(d.getMonth()+1)+'-'+p(d.getDate()); };
  const typeFile={BOTH:'Departmental-GDS',DS:'Departmental',GDS:'GDS',ALL:'All-Staff'};
  const fileBase=(sub,typeKey)=>('Staff-Directory_'+(typeFile[typeKey]||typeKey)+'_'+(sub||'All-Sub-Divisions')+'_'+today()).replace(/[^A-Za-z0-9._-]+/g,'-');

  /* ---------- Excel ---------- */
  function downloadExcel(groups,sub,typeKey){
    const wb=XLSX.utils.book_new();
    const used=new Set();
    const cols=COLS.filter(c=>c[3]==='must'||groups.some(([,rows])=>rows.some(r=>r[c[1]])));
    for(const [g,rows] of groups){
      let nm=g.replace(/[\\\/?*\[\]:]/g,' ').trim().slice(0,31)||'Sheet';
      let i=2; while(used.has(nm)){ nm=nm.slice(0,28)+' '+(i++); } used.add(nm);
      const aoa=[['Sl. No',...cols.map(c=>c[0])],
        ...rows.map((r,i2)=>[i2+1,...cols.map(c=>c[3]==='date'?dateCell(r[c[1]]):r[c[1]])])];
      const ws=XLSX.utils.aoa_to_sheet(aoa);
      ws['!cols']=[{wch:6},...cols.map(c=>({wch:c[2]}))];
      ws['!autofilter']={ref:ws['!ref']};
      XLSX.utils.book_append_sheet(wb,ws,nm);
    }
    XLSX.writeFile(wb,fileBase(sub,typeKey)+'.xlsx');
  }

  /* ---------- PDF (jsPDF + autotable, loaded on first use) ---------- */
  let pdfLoad=null;
  const loadScript=src=>new Promise((res,rej)=>{ const s=document.createElement('script'); s.src=src; s.onload=res; s.onerror=()=>rej(new Error('Could not load '+src)); document.head.appendChild(s); });
  function ensurePdfLibs(){
    if(window.jspdf&&window.jspdf.jsPDF&&window.jspdf.jsPDF.API.autoTable) return Promise.resolve();
    if(!pdfLoad) pdfLoad=loadScript('https://cdn.jsdelivr.net/npm/jspdf@2.5.1/dist/jspdf.umd.min.js')
      .then(()=>loadScript('https://cdn.jsdelivr.net/npm/jspdf-autotable@3.8.2/dist/jspdf.plugin.autotable.min.js'))
      .catch(e=>{ pdfLoad=null; throw e; });
    return pdfLoad;
  }
  // Stacked cells: "Label: value" lines, blanks skipped.
  const lines=(...a)=>a.map(x=>Array.isArray(x)?(x[1]?x[0]+': '+x[1]:''):x).filter(Boolean).join('\n');
  const PDF_COLS=[
    ['Sl.',24,(r,i)=>String(i+1)],
    ['Name / ID',112,r=>lines(r.name,['ID',r.id],['Father',r.father],r.gender,r.community)],
    ['Designation',88,r=>lines(r.desig,r.typeLabel===r.desig?'':r.typeLabel,['Level',r.level],['Edn',r.education])],
    ['Office','auto',r=>lines(r.officeName+(r.boso?' ('+r.boso+')':''),['ID',r.oid],['A/c Office',r.acct])],
    ['Birth / Joining',76,r=>lines(['DOB',r.dob],['DOJ',r.doj])],
    ['Contact',104,r=>lines(r.mobile,r.email,r.address,['PIN',r.pin])],
    ['PAN / Bank',112,r=>lines(['PAN',r.pan],['Aadhaar',r.aadhaar],['A/c',r.bankAcc],['IFSC',r.ifsc],['Bank',r.bankType])],
    ['Establishment / IDs',104,r=>lines(r.est,['Est. key',r.estKey],['Post ID',r.postId],['Payroll ID',r.payrollId],['DDO',r.ddo])],
    ['Status',60,r=>lines(r.status,['Exit',r.exitDate],r.exitReason,r.remarks)],
  ];
  function downloadPdf(groups,sub,typeKey){
    const {jsPDF}=window.jspdf;
    const doc=new jsPDF({orientation:'landscape',unit:'pt',format:'a4'});
    const pageW=doc.internal.pageSize.getWidth(), pageH=doc.internal.pageSize.getHeight();
    groups.forEach(([g,rows],gi)=>{
      if(gi>0) doc.addPage();
      doc.setFont('helvetica','bold'); doc.setFontSize(13); doc.setTextColor(31,56,100);
      doc.text('Department of Posts — Staff Directory, Karur Division',pageW/2,40,{align:'center'});
      doc.setFont('helvetica','normal'); doc.setFontSize(10); doc.setTextColor(60,72,88);
      doc.text('Sub Division: '+g+'   ·   '+(TYPES[typeKey]||TYPES.BOTH).label+'   ·   '+rows.length+' officials   ·   generated '+today(),pageW/2,58,{align:'center'});
      doc.autoTable({
        startY:72,
        head:[PDF_COLS.map(c=>c[0])],
        body:rows.map((r,i)=>PDF_COLS.map(c=>c[2](r,i))),
        rowPageBreak:'avoid',
        styles:{font:'helvetica',fontSize:7,cellPadding:3,overflow:'linebreak',textColor:[30,41,59]},
        headStyles:{fillColor:[31,56,100],textColor:255,fontStyle:'bold'},
        alternateRowStyles:{fillColor:[243,246,252]},
        columnStyles:Object.fromEntries(PDF_COLS.map((c,i)=>[i,{cellWidth:c[1],...(i===0?{halign:'right'}:{}),...(i===1?{textColor:[15,23,42]}:{})}])),
        margin:{left:24,right:24,top:28,bottom:34},
      });
    });
    const n=doc.getNumberOfPages();
    for(let i=1;i<=n;i++){
      doc.setPage(i); doc.setFont('helvetica','normal'); doc.setFontSize(8); doc.setTextColor(120,130,145);
      doc.text('Page '+i+' of '+n,pageW-24,pageH-16,{align:'right'});
      doc.text('Contains personal and bank details — for official use only · generated from the Employee Directory',24,pageH-16);
    }
    doc.save(fileBase(sub,typeKey)+'.pdf');
  }

  /* ---------- wire ---------- */
  async function run(kind){
    const btn=kind==='xlsx'?xlsBtn:pdfBtn;
    const old=btn.innerHTML; btn.disabled=true; btn.textContent='Preparing…';
    try{
      const sub=subSel.value, typeKey=typeSel.value||'BOTH';
      const groups=groupRows(await buildRows(),sub,typeKey);
      const total=groups.reduce((n,[,r])=>n+r.length,0);
      if(!total){ say('No staff to export for that selection — upload payroll data first.',true); return; }
      if(kind==='xlsx'){ downloadExcel(groups,sub,typeKey); }
      else { await ensurePdfLibs(); downloadPdf(groups,sub,typeKey); }
      say('Downloaded '+total+' officials · '+(TYPES[typeKey]||TYPES.BOTH).label+' · '+(sub||'all sub-divisions')+' · '+(kind==='xlsx'?'Excel':'PDF')+'.');
    }catch(e){ say('Download failed: '+e.message,true); }
    finally{ btn.disabled=false; btn.innerHTML=old; }
  }
  xlsBtn.addEventListener('click',()=>run('xlsx'));
  pdfBtn.addEventListener('click',()=>run('pdf'));
})();
