import { ChangeDetectorRef, Component, ElementRef, HostListener, OnInit, ViewChild } from '@angular/core';
import { PurchaseService, Purchase } from '../../core/services/purchase.service';
import { SupplierService, Supplier } from '../../core/services/supplier.service';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../core/services/toast.service';

type PurchaseTab='all'|'pending'|'received'|'cancelled';

@Component({selector:'app-purchase-list',templateUrl:'./purchase-list.component.html',styleUrls:['./purchase-list.component.css'],standalone:false})
export class PurchaseListComponent implements OnInit {
  @ViewChild('drawerClose') drawerClose?:ElementRef<HTMLButtonElement>;
  purchases:Purchase[]=[]; filteredPurchases:Purchase[]=[]; suppliers:Supplier[]=[];
  searchTerm=''; filterSupplierId:number|null=null; filterFromDate=''; filterToDate=''; activeTab:PurchaseTab='all';
  loading=true; loadError=false; actionId:number|null=null; selectedPurchase:Purchase|null=null; dateError='';
  private returnFocus?:HTMLElement;
  constructor(private purchaseService:PurchaseService,private supplierService:SupplierService,private authService:AuthService,private cdr:ChangeDetectorRef,private toast:ToastService){}
  ngOnInit():void{this.loadSuppliers();this.loadPurchases();}
  loadSuppliers():void{this.supplierService.getAllSuppliers().subscribe({next:data=>this.suppliers=data,error:error=>console.error('Error loading suppliers:',error)});}
  loadPurchases():void{this.loading=true;this.loadError=false;this.purchaseService.getAllPurchases().subscribe({next:data=>{this.purchases=data;this.loading=false;this.applyFilters();this.cdr.detectChanges();},error:error=>{console.error('Error loading purchases:',error);this.loading=false;this.loadError=true;this.toast.error(error.error?.message||'Impossible de charger les commandes');this.cdr.detectChanges();}});}
  applySearch():void{this.applyFilters();}
  applyFilters():void{
    if(this.filterFromDate&&this.filterToDate&&this.filterFromDate>this.filterToDate){this.dateError='La date de début doit précéder la date de fin.';return;}this.dateError='';
    const term=this.normalize(this.searchTerm.trim());
    this.filteredPurchases=this.purchases.filter(p=>this.matchesTab(p)&&(!this.filterSupplierId||p.supplierId===Number(this.filterSupplierId))&&(!this.filterFromDate||(p.purchaseDate||'').slice(0,10)>=this.filterFromDate)&&(!this.filterToDate||(p.purchaseDate||'').slice(0,10)<=this.filterToDate)&&(!term||this.normalize(`${p.orderNumber||''} ${p.supplier?.name||''}`).includes(term)));
  }
  setTab(tab:PurchaseTab):void{this.activeTab=tab;this.applyFilters();}
  clearFilters():void{this.searchTerm='';this.filterSupplierId=null;this.filterFromDate='';this.filterToDate='';this.activeTab='all';this.applyFilters();}
  get totalAmount():number{return this.purchases.filter(p=>p.status!=='ANNULEE').reduce((sum,p)=>sum+Number(p.totalAmount||0),0);}
  get pendingCount():number{return this.purchases.filter(p=>p.status==='COMMANDEE').length;}
  get receivedCount():number{return this.purchases.filter(p=>p.status==='RECUE').length;}
  get cancelledCount():number{return this.purchases.filter(p=>p.status==='ANNULEE').length;}
  get receivedRate():number{const active=this.purchases.filter(p=>p.status!=='ANNULEE');return active.length?Math.round(this.receivedCount/active.length*100):0;}
  canModify():boolean{return this.authService.hasAnyRole(['ADMIN','MANAGER']);}
  initials(name?:string):string{return(name||'F').split(/\s+/).slice(0,2).map(x=>x.charAt(0)).join('').toUpperCase();}
  statusLabel(status?:string):string{return status==='RECUE'?'Reçue':status==='COMMANDEE'?'À réceptionner':status==='ANNULEE'?'Annulée':status||'—';}
  lineTotal(item:any):number{return Number(item.lineTotal??(item.quantity*item.unitCost))||0;}
  openDetail(purchase:Purchase,event?:Event):void{this.returnFocus=event?.currentTarget as HTMLElement;this.selectedPurchase=purchase;setTimeout(()=>this.drawerClose?.nativeElement.focus());}
  closeDetail():void{this.selectedPurchase=null;setTimeout(()=>this.returnFocus?.focus());}
  @HostListener('document:keydown.escape') onEscape():void{if(this.selectedPurchase)this.closeDetail();}
  completePurchase(id:number):void{if(confirm('Réceptionner cette commande ? Le stock des produits sera augmenté.')){this.actionId=id;this.purchaseService.completePurchase(id).subscribe({next:()=>{this.actionId=null;this.toast.success('Commande reçue : stock mis à jour');this.closeDetail();this.loadPurchases();},error:err=>{this.actionId=null;this.toast.error(err.error?.message||'Réception impossible');}});}}
  cancelPurchase(id:number):void{if(confirm('Annuler cette commande ?')){this.actionId=id;this.purchaseService.cancelPurchase(id).subscribe({next:()=>{this.actionId=null;this.toast.success('Commande annulée');this.closeDetail();this.loadPurchases();},error:err=>{this.actionId=null;this.toast.error(err.error?.message||'Annulation impossible');}});}}
  private matchesTab(p:Purchase):boolean{return this.activeTab==='pending'?p.status==='COMMANDEE':this.activeTab==='received'?p.status==='RECUE':this.activeTab==='cancelled'?p.status==='ANNULEE':true;}
  private normalize(v:string):string{return v.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();}
}
