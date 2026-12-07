import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { CompanyService, CompanyInfo } from '../core/services/company.service';
import { AuthService } from '../core/services/auth.service';
import { ToastService } from '../core/services/toast.service';

/** Même format que le XSD de la plateforme fiscale (sinon toutes les déclarations seraient refusées). */
const FISCAL_NUMBER = /^([0-9]{7}[A-Z]\/[A-Z]\/[A-Z]\/[0-9]{3}|[0-9]{7}[A-Z]\/[A-Z]\/[0-9]{3})$/;

@Component({
  selector: 'app-company-info',
  templateUrl: './company-info.component.html',
  styleUrls: ['./company-info.component.css'],
  standalone: false,
})
export class CompanyInfoComponent implements OnInit {
  companyInfo: CompanyInfo | null = null;
  loading = true;
  editing = false;
  saving = false;
  error = '';
  isAdmin = false;
  form: FormGroup;

  constructor(
    private companyService: CompanyService,
    private auth: AuthService,
    private toast: ToastService,
    private fb: FormBuilder,
    private cdr: ChangeDetectorRef,
  ) {
    this.form = this.fb.group({
      name: ['', [Validators.required, Validators.maxLength(150)]],
      address: ['', Validators.maxLength(255)],
      nif: ['', [Validators.required, Validators.pattern(FISCAL_NUMBER)]],
      rc: ['', Validators.maxLength(60)],
      capital: ['', Validators.maxLength(60)],
      phone: ['', Validators.maxLength(30)],
      email: ['', [Validators.email, Validators.maxLength(150)]],
    });
  }

  ngOnInit(): void {
    this.isAdmin = this.auth.hasRole('ADMIN');
    this.loadCompanyInfo();
  }

  loadCompanyInfo(): void {
    this.loading = true;
    this.companyService.getCompanyInfo().subscribe({
      next: (info) => {
        this.companyInfo = info;
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.cdr.detectChanges();
      },
    });
  }

  startEdit(): void {
    if (!this.companyInfo) return;
    this.form.reset(this.companyInfo);
    this.error = '';
    this.editing = true;
  }

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving = true;
    this.error = '';
    this.companyService.updateCompanyInfo(this.form.getRawValue()).subscribe({
      next: (info) => {
        this.companyInfo = info;
        this.saving = false;
        this.editing = false;
        this.toast.success('Informations de l\'entreprise enregistrées');
        this.cdr.detectChanges();
      },
      error: (e) => {
        this.saving = false;
        this.error = e?.status === 403 ? 'Seul un administrateur peut modifier ces informations.'
          : e?.error?.fieldErrors?.fiscalNumber ? 'Matricule fiscal : ' + e.error.fieldErrors.fiscalNumber
          : e?.error?.message || 'Enregistrement impossible';
        this.cdr.detectChanges();
      },
    });
  }
}
