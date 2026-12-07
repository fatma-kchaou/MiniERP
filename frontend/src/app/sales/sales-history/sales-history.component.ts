import { ChangeDetectorRef, Component, ElementRef, HostListener, OnInit, ViewChild } from '@angular/core';
import { SaleService, SaleView } from '../../core/services/sale.service';
import { ToastService } from '../../core/services/toast.service';

type SaleTab = 'all' | 'valid' | 'cancelled' | 'follow';
type PeriodFilter = 'all' | 'month' | 'previous' | 'year';
type FiscalFilter = 'all' | 'declared' | 'pending' | 'rejected' | 'none';

@Component({ selector:'app-sales-history', templateUrl:'./sales-history.component.html', styleUrls:['./sales-history.component.css'], standalone:false })
export class SalesHistoryComponent implements OnInit {
  @ViewChild('drawerClose') drawerClose?: ElementRef<HTMLButtonElement>;
  sales: SaleView[] = [];
  filteredSales: SaleView[] = [];
  searchTerm = '';
  activeTab: SaleTab = 'all';
  periodFilter: PeriodFilter = 'all';
  fiscalFilter: FiscalFilter = 'all';
  loading = true;
  loadError = false;
  selectedSale: SaleView | null = null;
  actionSaleId: number | null = null;
  page = 1;
  readonly pageSize = 10;
  private returnFocus?: HTMLElement;

  constructor(private saleService: SaleService, private cdr: ChangeDetectorRef, private toast: ToastService) {}
  ngOnInit(): void { this.loadSales(); }

  loadSales(): void {
    this.loading=true; this.loadError=false;
    this.saleService.getAllSales().subscribe({
      next:data=>{ this.sales=data; this.loading=false; this.applyFilters(); this.cdr.detectChanges(); },
      error:error=>{ console.error('Error loading sales:',error); this.loading=false; this.loadError=true; this.toast.error(error.error?.message||'Impossible de charger les ventes'); }
    });
  }

  applyFilters(resetPage=true): void {
    const term=this.normalize(this.searchTerm.trim());
    this.filteredSales=this.sales.filter(sale=>this.matchesPeriod(sale)&&this.matchesFiscal(sale)&&this.matchesTab(sale)&&(!term||this.normalize([sale.invoiceNumber,sale.client?.name,sale.user?.username].filter(Boolean).join(' ')).includes(term)));
    if(resetPage) this.page=1;
  }
  setTab(tab:SaleTab):void{ this.activeTab=tab; this.applyFilters(); }
  resetFilters():void{ this.searchTerm=''; this.activeTab='all'; this.periodFilter='all'; this.fiscalFilter='all'; this.applyFilters(); }

  get periodSales():SaleView[]{ return this.sales.filter(s=>this.matchesPeriod(s)); }
  get totalRevenue():number{ return this.periodSales.filter(s=>s.status!=='ANNULEE').reduce((sum,s)=>sum+s.totalTtc,0); }
  get followCount():number{ return this.periodSales.filter(s=>this.needsFollow(s)).length; }
  get validCount():number{ return this.baseCountSales.filter(s=>s.status!=='ANNULEE').length; }
  get cancelledCount():number{ return this.baseCountSales.filter(s=>s.status==='ANNULEE').length; }
  get allCount():number{ return this.baseCountSales.length; }
  private get baseCountSales():SaleView[]{
    const term=this.normalize(this.searchTerm.trim());
    return this.sales.filter(s=>this.matchesPeriod(s)&&this.matchesFiscal(s)&&(!term||this.normalize([s.invoiceNumber,s.client?.name,s.user?.username].filter(Boolean).join(' ')).includes(term)));
  }
  get totalPages():number{ return Math.max(1,Math.ceil(this.filteredSales.length/this.pageSize)); }
  get pagedSales():SaleView[]{ const start=(this.page-1)*this.pageSize; return this.filteredSales.slice(start,start+this.pageSize); }
  previousPage():void{ if(this.page>1)this.page--; }
  nextPage():void{ if(this.page<this.totalPages)this.page++; }

  openDetail(sale:SaleView,event?:Event):void{ this.returnFocus=event?.currentTarget as HTMLElement; this.selectedSale=sale; setTimeout(()=>this.drawerClose?.nativeElement.focus()); }
  closeDetail():void{ this.selectedSale=null; setTimeout(()=>this.returnFocus?.focus()); }
  @HostListener('document:keydown.escape') onEscape():void{ if(this.selectedSale)this.closeDetail(); }

  initials(name?:string):string{ return (name||'Client').split(/\s+/).slice(0,2).map(x=>x.charAt(0)).join('').toUpperCase(); }
  statusLabel(status:string):string{ return status==='ANNULEE'?'Annulée':status==='VALIDEE'?'Validée':status; }
  fiscalLabel(s:SaleView):string{ switch(s.fiscalStatus){case'DECLAREE':return'Transmise';case'REJETEE':return'Erreur';case'EN_ATTENTE_DECLARATION':return'En attente';default:return'Non applicable';} }
  fiscalIcon(s:SaleView):string{ switch(s.fiscalStatus){case'DECLAREE':return'check';case'REJETEE':return'error_outline';case'EN_ATTENTE_DECLARATION':return'schedule';default:return'shield';} }
  fiscalClass(s:SaleView):string{ return s.fiscalStatus==='DECLAREE'?'declared':s.fiscalStatus==='REJETEE'?'rejected':s.fiscalStatus==='EN_ATTENTE_DECLARATION'?'pending':'neutral'; }
  periodLabel():string{ const now=new Date(); if(this.periodFilter==='month')return new Intl.DateTimeFormat('fr-FR',{month:'long',year:'numeric'}).format(now); if(this.periodFilter==='previous'){const d=new Date(now.getFullYear(),now.getMonth()-1,1);return new Intl.DateTimeFormat('fr-FR',{month:'long',year:'numeric'}).format(d);} if(this.periodFilter==='year')return String(now.getFullYear()); return'Toutes périodes'; }

  cancelSale(sale:SaleView):void{
    if(!confirm(`Annuler la vente ${sale.invoiceNumber} ? Le stock sera remis.`))return;
    this.actionSaleId=sale.id;
    this.saleService.cancelSale(sale.id).subscribe({next:()=>{this.actionSaleId=null;this.toast.success('Vente annulée, stock remis');this.closeDetail();this.loadSales();},error:err=>{this.actionSaleId=null;this.toast.error(err.error?.message||'Annulation impossible');}});
  }
  declareSale(sale:SaleView):void{
    this.actionSaleId=sale.id;
    this.saleService.declareSale(sale.id).subscribe({next:s=>{this.actionSaleId=null;s.fiscalStatus==='DECLAREE'?this.toast.success(`Facture déclarée : ${s.declarationNumber}`):this.toast.error(`Toujours ${this.fiscalLabel(s).toLowerCase()} : ${s.fiscalMessage||''}`,8000);this.selectedSale=s;this.loadSales();},error:err=>{this.actionSaleId=null;this.toast.error(err.error?.message||'Déclaration impossible');}});
  }

  private matchesTab(s:SaleView):boolean{ if(this.activeTab==='valid')return s.status!=='ANNULEE';if(this.activeTab==='cancelled')return s.status==='ANNULEE';if(this.activeTab==='follow')return this.needsFollow(s);return true; }
  private matchesFiscal(s:SaleView):boolean{ if(this.fiscalFilter==='declared')return s.fiscalStatus==='DECLAREE';if(this.fiscalFilter==='pending')return s.fiscalStatus==='EN_ATTENTE_DECLARATION';if(this.fiscalFilter==='rejected')return s.fiscalStatus==='REJETEE';if(this.fiscalFilter==='none')return !s.fiscalStatus;return true; }
  private matchesPeriod(s:SaleView):boolean{ if(this.periodFilter==='all')return true;const d=new Date(s.saleDate),n=new Date();if(this.periodFilter==='year')return d.getFullYear()===n.getFullYear();const offset=this.periodFilter==='previous'?1:0;const target=new Date(n.getFullYear(),n.getMonth()-offset,1);return d.getFullYear()===target.getFullYear()&&d.getMonth()===target.getMonth(); }
  private needsFollow(s:SaleView):boolean{ return s.status!=='ANNULEE'&&(s.fiscalStatus==='REJETEE'||s.fiscalStatus==='EN_ATTENTE_DECLARATION'); }
  private normalize(v:string):string{return v.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();}
}
